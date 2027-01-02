plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    application
}

dependencies {
    implementation("io.ktor:ktor-server-core-jvm:3.6.3")
    implementation("io.ktor:ktor-server-netty-jvm:3.6.3")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:3.6.3")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:3.6.3")
    implementation("io.ktor:ktor-server-cors-jvm:3.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
    implementation("ch.qos.logback:logback-classic:1.5.6")
}

application {
    mainClass.set("com.king.novels.server.MainKt")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
