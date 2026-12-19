package com.moim.post

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository

/** moim.image-store=db 일 때 사진 파일 자체를 DB에 보관한다. (무료 클라우드 서버는 디스크가 재시작 때 지워지므로) */
@Entity
@Table(name = "stored_images")
class StoredImage(
    @Id
    @Column(length = 64)
    val name: String,
    @Column(nullable = false, length = 32)
    val contentType: String,
    @Column(nullable = false, length = 20_000_000)
    val data: ByteArray,
)

interface StoredImageRepository : JpaRepository<StoredImage, String>
