package com.moim.post

import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.util.concurrent.TimeUnit

/** 업로드된 사진을 내려준다. 파일 이름이 매번 새로 만들어지므로 오래 캐시해도 된다. */
@RestController
class ImageController(private val storage: ImageStorage) {

    @GetMapping("/uploads/{name}")
    fun image(@PathVariable name: String): ResponseEntity<ByteArray> {
        val image = storage.load(name) ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(image.contentType))
            .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable())
            .body(image.data)
    }
}
