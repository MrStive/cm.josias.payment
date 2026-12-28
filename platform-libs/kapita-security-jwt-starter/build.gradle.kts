plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    api(project(":kapita-security-jwt-autoconfigure"))
    api("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "kapita-security-jwt-starter"
        }
    }
}
