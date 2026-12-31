plugins {
    java
    id("org.springframework.boot") version "4.1.4"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "8.12.0"
}

group = "com.yakmeogeotgae"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

val archunitVersion = "1.5.1"
val springdocVersion = "3.2.1"
val jjwtVersion = "0.13.0"
val firebaseAdminVersion = "9.12.0"
val guavaVersion = "33.8.0-jre"
val lombok = "org.projectlombok:lombok"

dependencies {
    // firebase-admin이 가져오는 Guava의 취약점 때문에 버전을 올려 둔다. firebase-admin이 이 이상을 가져오면 지운다.
    constraints {
        implementation("com.google.guava:guava:$guavaVersion")
    }

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
    implementation("com.google.firebase:firebase-admin:$firebaseAdminVersion")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    compileOnly(lombok)
    annotationProcessor(lombok)
    testCompileOnly(lombok)
    testAnnotationProcessor(lombok)

    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("com.tngtech.archunit:archunit-junit5:$archunitVersion")
    testRuntimeOnly("com.h2database:h2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
    // 개발 PC의 시간대가 서버의 시간대와 같아도, 앱의 시간대 설정이 빠지면 테스트가 실패하게 한다.
    systemProperty("user.timezone", "UTC")
}

// 실행하는 jar는 bootJar 하나다. 일반 jar를 만들지 않아야 CI가 jar를 하나로 고른다.
tasks.named<Jar>("jar") {
    enabled = false
}

spotless {
    java {
        target("src/**/*.java")
        eclipse().configFile("config/spotless/eclipse-formatter.xml")
        removeUnusedImports()
        importOrder("\\#", "")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
