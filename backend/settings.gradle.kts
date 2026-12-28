// 배포 서버에서 Maven Central이 요청을 막을 때(429)를 대비해 Google이 운영하는 복사본에서 먼저 받는다.
pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "moim-backend"
