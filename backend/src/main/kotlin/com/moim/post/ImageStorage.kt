package com.moim.post

import com.moim.common.BadRequestException
import com.moim.config.MoimProperties
import org.springframework.stereotype.Component
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID

/**
 * 업로드한 사진을 저장한다.
 * - moim.image-store=file(기본): 서버 폴더(moim.upload-dir)
 * - moim.image-store=db: 데이터베이스(stored_images 테이블)
 * 어느 쪽이든 공개 경로는 /uploads/파일명 이고 ImageController가 내려준다.
 */
@Component
class ImageStorage(properties: MoimProperties, private val images: StoredImageRepository) {

    class Image(val contentType: String, val data: ByteArray)

    private val inDb = properties.imageStore.equals("db", ignoreCase = true)
    private val root: Path = Paths.get(properties.uploadDir).toAbsolutePath().normalize()
        .also { if (!inDb) Files.createDirectories(it) }

    /** 저장 후 공개 경로(/uploads/파일명)를 돌려준다. */
    fun store(file: MultipartFile): String {
        if (file.isEmpty) throw BadRequestException("빈 파일은 올릴 수 없습니다.")
        val bytes = file.bytes
        val extension = detectExtension(bytes)
            ?: throw BadRequestException("JPG, PNG, GIF, WEBP 사진만 올릴 수 있습니다.")
        val name = "${UUID.randomUUID()}.$extension"
        if (inDb) images.save(StoredImage(name, contentTypeOf(extension), bytes))
        else Files.write(root.resolve(name), bytes)
        return "/uploads/$name"
    }

    fun load(name: String): Image? {
        if (!NAME.matches(name)) return null
        if (inDb) return images.findById(name).orElse(null)?.let { Image(it.contentType, it.data) }
        val target = root.resolve(name).normalize()
        if (target.parent != root || !Files.isRegularFile(target)) return null
        return Image(contentTypeOf(name.substringAfterLast('.')), Files.readAllBytes(target))
    }

    fun delete(publicPath: String) {
        val name = publicPath.removePrefix("/uploads/")
        if (!NAME.matches(name)) return
        if (inDb) {
            if (images.existsById(name)) images.deleteById(name)
            return
        }
        val target = root.resolve(name).normalize()
        if (target.parent == root) Files.deleteIfExists(target)
    }

    private fun contentTypeOf(extension: String) = when (extension.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }

    private fun detectExtension(h: ByteArray): String? {
        fun at(i: Int) = if (i < h.size) h[i].toInt() and 0xff else -1
        return when {
            at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF -> "jpg"
            at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47 -> "png"
            at(0) == 0x47 && at(1) == 0x49 && at(2) == 0x46 -> "gif"
            at(0) == 0x52 && at(1) == 0x49 && at(2) == 0x46 && at(3) == 0x46 &&
                at(8) == 0x57 && at(9) == 0x45 && at(10) == 0x42 && at(11) == 0x50 -> "webp"
            else -> null
        }
    }

    private companion object {
        val NAME = Regex("^[A-Za-z0-9-]+\\.(jpg|jpeg|png|gif|webp)$")
    }
}
