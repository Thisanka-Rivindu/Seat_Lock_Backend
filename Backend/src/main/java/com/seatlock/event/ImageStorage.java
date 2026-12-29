package com.seatlock.event;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.seatlock.common.ApiException;

/** All code that touches image files. Its methods that change files must run inside a transaction. */
@Component
class ImageStorage {

	private static final Logger log = LoggerFactory.getLogger(ImageStorage.class);

	private static final long MAX_BYTES = 5 * 1024 * 1024;

	private static final Pattern OUR_FILENAME = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png|webp)");

	private static final byte[] JPEG_START = HexFormat.of().parseHex("ffd8ff");

	private static final byte[] PNG_START = HexFormat.of().parseHex("89504e470d0a1a0a");

	private final Path folder;

	ImageStorage(@Value("${app.image-dir}") Path folder) throws IOException {
		this.folder = Files.createDirectories(folder.toAbsolutePath());
	}

	/** Saves the image with a random name. If the transaction is undone, the file is deleted again. */
	String save(MultipartFile image) {
		if (image.getSize() > MAX_BYTES) {
			throw invalidImage("The image can be at most 5 MB.");
		}
		String filename = UUID.randomUUID() + findExtension(image);
		runAfterTransaction(TransactionSynchronization.STATUS_ROLLED_BACK, () -> delete(filename));
		try (InputStream content = image.getInputStream()) {
			Files.copy(content, folder.resolve(filename));
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Could not save the image", ex);
		}
		return filename;
	}

	/** Deletes the image only when the database change is really saved. */
	void deleteAfterCommit(String filename) {
		runAfterTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> delete(filename));
	}

	Optional<Resource> find(String filename) {
		// Accepting only our own names also stops addresses such as ../secret.txt
		if (!OUR_FILENAME.matcher(filename).matches()) {
			return Optional.empty();
		}
		return Optional.<Resource>of(new FileSystemResource(folder.resolve(filename))).filter(Resource::exists);
	}

	/** Looks at the first bytes of the file, because a file name can lie. */
	private static String findExtension(MultipartFile image) {
		byte[] start;
		try (InputStream content = image.getInputStream()) {
			start = content.readNBytes(12);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Could not read the image", ex);
		}
		if (startsWith(start, JPEG_START)) {
			return ".jpg";
		}
		if (startsWith(start, PNG_START)) {
			return ".png";
		}
		String text = new String(start, StandardCharsets.ISO_8859_1);
		if (text.startsWith("RIFF") && text.endsWith("WEBP")) {
			return ".webp";
		}
		throw invalidImage("The image must be a JPEG, PNG or WebP file.");
	}

	private static boolean startsWith(byte[] content, byte[] start) {
		return content.length >= start.length
				&& Arrays.equals(content, 0, start.length, start, 0, start.length);
	}

	private static ApiException invalidImage(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", message);
	}

	private static void runAfterTransaction(int wantedStatus, Runnable action) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == wantedStatus) {
					action.run();
				}
			}
		});
	}

	private void delete(String filename) {
		try {
			Files.deleteIfExists(folder.resolve(filename));
		}
		catch (IOException ex) {
			log.warn("Could not delete the image {}", filename, ex);
		}
	}

}
