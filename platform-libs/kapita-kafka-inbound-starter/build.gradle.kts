plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    api(project(":kapita-kafka-inbound-autoconfigure"))
    api("org.springframework.boot:spring-boot-starter-json")
    api("org.springframework.kafka:spring-kafka")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "kapita-kafka-inbound-starter"
        }
    }
}
