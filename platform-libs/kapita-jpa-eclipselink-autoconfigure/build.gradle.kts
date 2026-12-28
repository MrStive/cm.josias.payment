plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    api(project(":kapita-domain-entity-core"))
    api("org.springframework.boot:spring-boot-autoconfigure")
    api("org.springframework.boot:spring-boot-jdbc")
    api("org.springframework.boot:spring-boot-persistence")
    api("org.springframework:spring-orm")
    api("org.springframework.data:spring-data-jpa")
    api("org.eclipse.persistence:org.eclipse.persistence.jpa:5.0.2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-jdbc")
    testRuntimeOnly("com.h2database:h2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "kapita-jpa-eclipselink-autoconfigure"
        }
    }
}
