package com.seatlock.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class ImageStorageTests {

	private static final byte[] PNG = HexFormat.of().parseHex("89504e470d0a1a0a00000000");

	@TempDir
	private Path folder;

	private ImageStorage storage;

	@BeforeEach
	void startTransaction() throws IOException {
		storage = new ImageStorage(folder);
		TransactionSynchronizationManager.initSynchronization();
	}

	@AfterEach
	void clear() {
		TransactionSynchronizationManager.clear();
	}

	@ParameterizedTest
	@CsvSource({ "ffd8ffe000104a4649460001, .jpg", "89504e470d0a1a0a0000000d, .png", "524946460000000057454250, .webp" })
	void theRealContentDecidesTheTypeAndTheNameIsRandom(String content, String extension) {
		String filename = storage.save(file("../evil.html", HexFormat.of().parseHex(content)));

		assertThat(filename).endsWith(extension).doesNotContain("evil");
		assertThat(folder.resolve(filename)).exists();
	}

	@Test
	void otherFilesAreRefusedEvenWithAnImageName() {
		assertThatThrownBy(() -> storage.save(file("photo.png", "<html>".getBytes(StandardCharsets.UTF_8))))
				.hasMessageContaining("JPEG, PNG or WebP");
		assertThatThrownBy(() -> storage.save(file("photo.png", new byte[0]))).hasMessageContaining("JPEG");
		assertThat(folder).isEmptyDirectory();
	}

	@Test
	void anImageCanHaveExactlyFiveMegabytes() {
		int limit = 5 * 1024 * 1024;

		assertThat(storage.save(file("a.png", Arrays.copyOf(PNG, limit)))).endsWith(".png");
		assertThatThrownBy(() -> storage.save(file("a.png", Arrays.copyOf(PNG, limit + 1))))
				.hasMessageContaining("5 MB");
	}

	@Test
	void aNewImageIsDeletedIfTheTransactionIsUndone() {
		storage.save(file("a.png", PNG));

		endTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

		assertThat(folder).isEmptyDirectory();
	}

	@Test
	void anOldImageIsDeletedOnlyAfterTheChangeIsSaved() throws IOException {
		Path old = Files.write(folder.resolve("old.png"), PNG);
		storage.deleteAfterCommit("old.png");
		assertThat(old).exists();

		endTransaction(TransactionSynchronization.STATUS_COMMITTED);

		assertThat(old).doesNotExist();
	}

	@Test
	void anOldImageStaysIfTheTransactionIsUndone() throws IOException {
		Path old = Files.write(folder.resolve("old.png"), PNG);
		storage.deleteAfterCommit("old.png");

		endTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

		assertThat(old).exists();
	}

	@ParameterizedTest
	@ValueSource(strings = { "secret.txt", "../secret.txt", "..\\secret.txt" })
	void onlyOurOwnFileNamesCanBeOpened(String filename) throws IOException {
		Files.writeString(folder.resolve("secret.txt"), "secret");

		assertThat(storage.find(filename)).isEmpty();
	}

	private static void endTransaction(int status) {
		TransactionSynchronizationManager.getSynchronizations().forEach(action -> action.afterCompletion(status));
	}

	private static MockMultipartFile file(String name, byte[] content) {
		return new MockMultipartFile("image", name, "image/png", content);
	}

}
