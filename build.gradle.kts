plugins {
    java
    id("org.springframework.boot") version "4.1.3"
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
val lombok = "org.projectlombok:lombok"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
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
    // 문서 검사가 읽는 파일이다. 입력으로 두지 않으면 문서만 바꾼 뒤의 테스트를 Gradle이 건너뛴다.
    inputs.files(
        "AGENTS.md",
        "CLAUDE.md",
        fileTree("docs"),
        fileTree(".claude") { exclude("worktrees/**") },
        fileTree(".github"),
        fileTree("config"),
    ).withPropertyName("documents").withPathSensitivity(PathSensitivity.RELATIVE)
    // 소스를 읽는 검사의 파일이다. 컴파일 결과가 같은 변경(예: var를 타입으로 바꿈) 뒤에도 테스트가 다시 돈다.
    inputs.files(fileTree("src")).withPropertyName("sources").withPathSensitivity(PathSensitivity.RELATIVE)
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
