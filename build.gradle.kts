plugins {
    kotlin("jvm") version "2.0.0"
    id("com.gradleup.shadow") version "8.3.0"
    id("xyz.jpenilla.run-paper") version "2.3.1"
}

group = "com.error0403"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.rosewooddev.io/repository/public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://repo.momirealms.net/releases/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.18.2-R0.1-SNAPSHOT")
    implementation(kotlin("stdlib-jdk8"))
    implementation("com.zaxxer:HikariCP:4.0.3")
    implementation("redis.clients:jedis:5.1.0")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1")
    compileOnly("org.black_ixx:playerpoints:3.2.7")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("net.momirealms:craft-engine-core:0.0.67")
    compileOnly("net.momirealms:craft-engine-bukkit:0.0.67")
}


tasks {
    runServer {
        minecraftVersion("1.21")
    }
    shadowJar {
        relocate("com.zaxxer.hikari", "com.error0403.easyLevels.libs.hikari")
        relocate("redis.clients", "com.error0403.easyLevels.libs.redis")
        relocate("org.apache.commons.pool2", "com.error0403.easyLevels.libs.pool2")
        relocate("org.json", "com.error0403.easyLevels.libs.json")
        archiveClassifier.set("")
    }
}

kotlin {
    jvmToolchain(21)
}

tasks.build {
    dependsOn("shadowJar")
}

tasks.processResources {
    val props = mapOf("version" to version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}
