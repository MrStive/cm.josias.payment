plugins {
    java
    id("org.springframework.boot") version "4.1.0"
    id("org.openapi.generator") version "7.11.0"
    id("com.diffplug.spotless") version "7.0.4"
}

group = "cm.josias"
version = "0.0.1-SNAPSHOT"

val kapitaPlatformVersion =
    providers
        .gradleProperty("kapitaPlatformVersion")
        .orElse(providers.environmentVariable("KAPITA_PLATFORM_VERSION"))
        .orElse("0.2.0-SNAPSHOT")
        .get()

val mapstructVersion = "1.6.3"
val lombokVersion = "1.18.46"
val cucumberVersion = "7.34.3"
val swaggerAnnotationsVersion = "2.2.55"
val springdocVersion = "3.1.1"
val resilience4jVersion = "2.3.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenLocal()
    mavenCentral()
}

configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}

dependencies {
    implementation(platform("com.domeni.kapita:kapita-platform-bom:$kapitaPlatformVersion"))
    compileOnly(platform("com.domeni.kapita:kapita-platform-bom:$kapitaPlatformVersion"))
    annotationProcessor(platform("com.domeni.kapita:kapita-platform-bom:$kapitaPlatformVersion"))
    testImplementation(platform("com.domeni.kapita:kapita-platform-bom:$kapitaPlatformVersion"))
    testCompileOnly(platform("com.domeni.kapita:kapita-platform-bom:$kapitaPlatformVersion"))
    testAnnotationProcessor(platform("com.domeni.kapita:kapita-platform-bom:$kapitaPlatformVersion"))

    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.kafka:spring-kafka")
    implementation("com.domeni.kapita:kapita-security-jwt-starter")
    implementation("com.domeni.kapita:kapita-jpa-eclipselink-starter")
    implementation("com.domeni.kapita:kapita-kafka-inbound-starter")
    implementation("org.springframework.boot:spring-boot-starter-liquibase")
    implementation("org.postgresql:postgresql")
    implementation("org.jspecify:jspecify:1.0.0")
    implementation("io.github.resilience4j:resilience4j-circuitbreaker:$resilience4jVersion")
    implementation("io.github.resilience4j:resilience4j-retry:$resilience4jVersion")

    // Lombok
    compileOnly("org.projectlombok:lombok:$lombokVersion")
    annotationProcessor("org.projectlombok:lombok:$lombokVersion")
    testCompileOnly("org.projectlombok:lombok:$lombokVersion")
    testAnnotationProcessor("org.projectlombok:lombok:$lombokVersion")

    // MapStruct
    implementation("org.mapstruct:mapstruct:$mapstructVersion")
    annotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")
    testAnnotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")

    // OpenAPI
    implementation("io.swagger.core.v3:swagger-annotations:$swaggerAnnotationsVersion")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")

    // Test
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.awaitility:awaitility")
    testImplementation("io.cucumber:cucumber-java:$cucumberVersion")
    testImplementation("io.cucumber:cucumber-java8:$cucumberVersion")
    testImplementation("io.cucumber:cucumber-spring:$cucumberVersion")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-kafka")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 25
}

tasks.test {
    useJUnitPlatform {
        excludeTags("e2e", "data")
    }
    jvmArgs("-Dnet.bytebuddy.experimental=true")
}

tasks.register<Test>("dataTest") {
    group = "verification"
    description = "Runs persistence, Liquibase, outbox, and inbox data tests with Testcontainers PostgreSQL."
    testClassesDirs =
        sourceSets.test
            .get()
            .output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform {
        includeTags("data")
    }
    jvmArgs("-Dnet.bytebuddy.experimental=true")
}

tasks.register<JavaExec>("e2eTest") {
    group = "verification"
    description = "Runs end-to-end tests with Cucumber."
    dependsOn("testClasses")
    mainClass.set("io.cucumber.core.cli.Main")
    classpath = sourceSets.test.get().runtimeClasspath
    jvmArgs("-Dnet.bytebuddy.experimental=true")
    args =
        listOf(
            "--plugin",
            "pretty",
            "--plugin",
            "html:build/cucumber-reports/html/index.html",
            "--plugin",
            "json:build/cucumber-reports/json/cucumber.json",
            "--plugin",
            "junit:build/cucumber-reports/junit/cucumber.xml",
            "--tags",
            "@e2e and not @Disabled",
            "--glue",
            "cm.josias.payment.e2e",
            "src/test/resources/cm/josias/payment/e2e/features",
        )
}

tasks.register<org.openapitools.generator.gradle.plugin.tasks.GenerateTask>("mainOpenApiGenerate") {
    generatorName = "spring"
    templateDir.set("$rootDir/specs/openapi/templates/spring-boot")
    inputSpec = "$rootDir/specs/openapi/inbound/main.yaml"
    outputDir =
        layout.buildDirectory
            .dir("generated/sources/openapi/main")
            .get()
            .asFile.path
    apiPackage = "cm.josias.generated.payment.adapter.rest.inbound.api"
    modelPackage = "cm.josias.generated.payment.adapter.rest.inbound.dto"
    configOptions =
        mapOf(
            "dateLibrary" to "java8-localdatetime",
            "library" to "spring-boot",
            "interfaceOnly" to "true",
            "useTags" to "true",
            "skipDefaultInterface" to "true",
            "useSpringBoot3" to "true",
            "openApiNullable" to "false",
        )
    typeMappings =
        mapOf(
            "time" to "java.time.LocalTime",
            "date" to "java.time.LocalDate",
            "date-time" to "java.time.LocalDateTime",
        )
    importMappings =
        mapOf(
            "LocalTime" to "java.time.LocalTime",
            "LocalDate" to "java.time.LocalDate",
            "LocalDateTime" to "java.time.LocalDateTime",
        )
    val generatedSourceCodeDir =
        file(
            outputDir.get() +
                "/src/main/java/cm/josias/generated/payment/adapter/rest/inbound",
        )
    doFirst { file(outputDir.get()).deleteRecursively() }
    onlyIf {
        !file(generatedSourceCodeDir.path + "/api/PaymentRequestApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/TransactionApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/AuditApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/ProviderApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/PaymentMethodApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/WebhookApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/NotificationApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/ManualPaymentApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/RefundApi.java").exists() ||
            !file(generatedSourceCodeDir.path + "/api/ReconciliationApi.java").exists() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/PaymentRequestApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/TransactionApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/AuditApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/ProviderApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/PaymentMethodApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/WebhookApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/NotificationApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/ManualPaymentApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/RefundApi.java").lastModified() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/api/ReconciliationApi.java").lastModified()
    }
}

tasks.register<org.openapitools.generator.gradle.plugin.tasks.GenerateTask>(
    "domainEventsOpenApiGenerate",
) {
    generatorName = "spring"
    templateDir.set("$rootDir/specs/openapi/templates/spring-boot")
    inputSpec = "$rootDir/specs/openapi/outbound/domain-events.yaml"
    outputDir =
        layout.buildDirectory
            .dir("generated/sources/openapi/domain-events")
            .get()
            .asFile.path
    modelPackage = "cm.josias.generated.payment.adapter.outbound.messaging"
    invokerPackage.set("cm.josias.generated.payment.adapter.outbound.messaging.support")
    configOptions =
        mapOf(
            "dateLibrary" to "java8-localdatetime",
            "library" to "spring-boot",
            "interfaceOnly" to "true",
            "useTags" to "true",
            "skipDefaultInterface" to "true",
            "useSpringBoot3" to "true",
            "openApiNullable" to "false",
        )
    modelFilesConstrainedTo.set(
        listOf(
            "PaymentSucceededEventDTO",
            "PaymentFailedEventDTO",
            "PaymentCancelledEventDTO",
            "PaymentExpiredEventDTO",
            "PaymentRecordedEventDTO",
            "PaymentValidatedEventDTO",
            "PaymentRejectedEventDTO",
            "PaymentRecordCorrectedEventDTO",
            "PaymentRecordCancelledEventDTO",
            "RefundSucceededEventDTO",
            "RefundFailedEventDTO",
            "DomainEventEnvelopePayload",
            "DomainEventType",
        ),
    )
    typeMappings =
        mapOf(
            "time" to "java.time.LocalTime",
            "date" to "java.time.LocalDate",
            "date-time" to "java.time.LocalDateTime",
        )
    importMappings =
        mapOf(
            "LocalTime" to "java.time.LocalTime",
            "LocalDate" to "java.time.LocalDate",
            "LocalDateTime" to "java.time.LocalDateTime",
        )
    val generatedSourceCodeDir =
        file(
            outputDir.get() +
                "/src/main/java/cm/josias/generated/payment/adapter/outbound/messaging",
        )
    doFirst { file(outputDir.get()).deleteRecursively() }
    onlyIf {
        !file(generatedSourceCodeDir.path + "/PaymentCancelledEventDTO.java").exists() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/PaymentCancelledEventDTO.java").lastModified()
    }
}

tasks.register<org.openapitools.generator.gradle.plugin.tasks.GenerateTask>(
    "inboundEventsOpenApiGenerate",
) {
    generatorName = "spring"
    templateDir.set("$rootDir/specs/openapi/templates/spring-boot")
    inputSpec = "$rootDir/specs/openapi/inbound/inbound-events.yaml"
    outputDir =
        layout.buildDirectory
            .dir("generated/sources/openapi/inbound-events")
            .get()
            .asFile.path
    modelPackage = "cm.josias.generated.payment.adapter.inbound.messaging"
    invokerPackage.set("cm.josias.generated.payment.adapter.inbound.messaging.support")
    configOptions =
        mapOf(
            "dateLibrary" to "java8-localdatetime",
            "library" to "spring-boot",
            "interfaceOnly" to "true",
            "useTags" to "true",
            "skipDefaultInterface" to "true",
            "useSpringBoot3" to "true",
            "openApiNullable" to "false",
        )
    modelFilesConstrainedTo.set(
        listOf(
            "PaymentRequestCancelRequestedEventDTO",
            "DomainEventType",
        ),
    )
    typeMappings =
        mapOf(
            "time" to "java.time.LocalTime",
            "date" to "java.time.LocalDate",
            "date-time" to "java.time.LocalDateTime",
        )
    importMappings =
        mapOf(
            "LocalTime" to "java.time.LocalTime",
            "LocalDate" to "java.time.LocalDate",
            "LocalDateTime" to "java.time.LocalDateTime",
        )
    val generatedSourceCodeDir =
        file(
            outputDir.get() +
                "/src/main/java/cm/josias/generated/payment/adapter/inbound/messaging",
        )
    doFirst { file(outputDir.get()).deleteRecursively() }
    onlyIf {
        !file(generatedSourceCodeDir.path + "/PaymentRequestCancelRequestedEventDTO.java").exists() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/PaymentRequestCancelRequestedEventDTO.java").lastModified()
    }
}

tasks.register<org.openapitools.generator.gradle.plugin.tasks.GenerateTask>(
    "flutterwaveOpenApiGenerate",
) {
    generatorName = "spring"
    templateDir.set("$rootDir/specs/openapi/templates/spring-boot")
    inputSpec = "$rootDir/specs/openapi/outbound/flutterwave-v3.yaml"
    outputDir =
        layout.buildDirectory
            .dir("generated/sources/openapi/flutterwave")
            .get()
            .asFile.path
    modelPackage = "cm.josias.generated.payment.adapter.outbound.provider.flutterwave"
    invokerPackage.set("cm.josias.generated.payment.adapter.outbound.provider.flutterwave.support")
    globalProperties.set(
        mapOf(
            "models" to "",
            "modelDocs" to "false",
            "modelTests" to "false",
        ),
    )
    configOptions =
        mapOf(
            "dateLibrary" to "java8-localdatetime",
            "library" to "spring-boot",
            "interfaceOnly" to "true",
            "useTags" to "true",
            "skipDefaultInterface" to "true",
            "useSpringBoot3" to "true",
            "openApiNullable" to "false",
        )
    typeMappings =
        mapOf(
            "time" to "java.time.LocalTime",
            "date" to "java.time.LocalDate",
            "date-time" to "java.time.LocalDateTime",
        )
    importMappings =
        mapOf(
            "LocalTime" to "java.time.LocalTime",
            "LocalDate" to "java.time.LocalDate",
            "LocalDateTime" to "java.time.LocalDateTime",
        )
    val generatedSourceCodeDir =
        file(
            outputDir.get() +
                "/src/main/java/cm/josias/generated/payment/adapter/outbound/provider/flutterwave",
        )
    doFirst { file(outputDir.get()).deleteRecursively() }
    onlyIf {
        !file(generatedSourceCodeDir.path + "/StandardPaymentRequest.java").exists() ||
            file(inputSpec.get()).lastModified() >
            file(generatedSourceCodeDir.path + "/StandardPaymentRequest.java").lastModified()
    }
}

tasks.named<JavaCompile>("compileJava") {
    dependsOn(
        tasks.named("mainOpenApiGenerate"),
        tasks.named("domainEventsOpenApiGenerate"),
        tasks.named("inboundEventsOpenApiGenerate"),
        tasks.named("flutterwaveOpenApiGenerate"),
    )
}

sourceSets.main.get().java.srcDir(
    layout.buildDirectory
        .dir("generated/sources/openapi/main/src/main/java")
        .get()
        .asFile.path,
)
sourceSets.main.get().java.srcDir(
    layout.buildDirectory
        .dir("generated/sources/openapi/domain-events/src/main/java")
        .get()
        .asFile.path,
)
sourceSets.main.get().java.srcDir(
    layout.buildDirectory
        .dir("generated/sources/openapi/inbound-events/src/main/java")
        .get()
        .asFile.path,
)
sourceSets.main.get().java.srcDir(
    layout.buildDirectory
        .dir("generated/sources/openapi/flutterwave/src/main/java")
        .get()
        .asFile.path,
)

spotless {
    java {
        targetExclude("build/**")
        toggleOffOn()
        googleJavaFormat("1.30.0")
            .reflowLongStrings()
            .formatJavadoc(true)
            .reorderImports(true)
            .groupArtifact("com.google.googlejavaformat:google-java-format")
    }
    kotlin {
        targetExclude("build/**")
        target("**/*.kts")
        ktlint("1.5.0")
    }
    format("xml", {
        targetExclude("build/**")
        target("src/**/*.xml")
        charset("UTF-8")
    })
    yaml {
        targetExclude("build/**")
        target("src/*/resources/**/*.yaml", "src/*/resources/**/*.yml", "specs/openapi/**/*.yaml")
        jackson()
            .feature("ORDER_MAP_ENTRIES_BY_KEYS", true)
    }
    gherkin {
        targetExclude("build/**")
        target("src/test/resources/**/*.feature")
        gherkinUtils()
            .version("9.0.0")
    }
}
