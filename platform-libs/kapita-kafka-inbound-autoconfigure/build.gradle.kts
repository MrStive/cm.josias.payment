plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    annotationProcessor(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    api("org.springframework.boot:spring-boot-autoconfigure")
    api("org.springframework.boot:spring-boot-jackson")
    api("org.springframework.boot:spring-boot-jdbc")
    api("org.springframework.boot:spring-boot-kafka")
    api("org.springframework.kafka:spring-kafka")
    api("org.slf4j:slf4j-api")
    api("org.jspecify:jspecify:1.0.0")
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testCompileOnly(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    testCompileOnly("org.projectlombok:lombok")
    testAnnotationProcessor(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    testAnnotationProcessor("org.projectlombok:lombok")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "kapita-kafka-inbound-autoconfigure"
        }
    }
}
