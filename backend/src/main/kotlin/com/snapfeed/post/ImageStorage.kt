package com.snapfeed.post

import com.snapfeed.common.BadRequestException
import com.snapfeed.config.SnapfeedProperties
import org.springframework.stereotype.Component
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID

/** 업로드한 사진을 로컬 디스크(snapfeed.upload-dir)에 저장한다. */
@Component
class ImageStorage(properties: SnapfeedProperties) {

    private val root: Path = Paths.get(properties.uploadDir).toAbsolutePath().normalize().also(Files::createDirectories)

    /** 저장 후 공개 경로(/uploads/파일명)를 돌려준다. */
    fun store(file: MultipartFile): String {
        if (file.isEmpty) throw BadRequestException("빈 파일은 올릴 수 없습니다.")
        val header = file.inputStream.use { it.readNBytes(12) }
        val extension = detectExtension(header)
            ?: throw BadRequestException("JPG, PNG, GIF, WEBP 사진만 올릴 수 있습니다.")
        val name = "${UUID.randomUUID()}.$extension"
        file.inputStream.use { Files.copy(it, root.resolve(name)) }
        return "/uploads/$name"
    }

    fun delete(publicPath: String) {
        val name = publicPath.removePrefix("/uploads/")
        val target = root.resolve(name).normalize()
        if (target.parent == root) Files.deleteIfExists(target)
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
}
