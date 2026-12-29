package com.seatlock.event;

import java.time.Duration;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.seatlock.common.ApiException;

@RestController
class ImageController {

	private final ImageStorage imageStorage;

	ImageController(ImageStorage imageStorage) {
		this.imageStorage = imageStorage;
	}

	@GetMapping("/api/images/{filename}")
	ResponseEntity<Resource> getImage(@PathVariable String filename) {
		Resource image = imageStorage.find(filename)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Image not found."));
		return ResponseEntity.ok()
				.contentType(MediaTypeFactory.getMediaType(filename).orElseThrow())
				// A new image always gets a new name, so browsers can keep this one
				.cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic())
				.body(image);
	}

}
