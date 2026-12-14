import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.net.URI
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.ow2.asm:asm:9.9")
    }
}

plugins {
    kotlin("jvm") version "2.4.10"
}

version = project.property("mod_version") as String
group = project.property("maven_group") as String

base {
    archivesName.set(project.property("archives_base_name") as String)
}

val targetJavaVersion = 25
java {
    toolchain.languageVersion = JavaLanguageVersion.of(targetJavaVersion)
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/") {
        content {
            includeGroup("net.fabricmc")
        }
    }
}

val minecraftVersion = project.property("minecraft_version") as String
val mcDir = layout.buildDirectory.dir("mc")
val accessWidener = file("src/main/resources/extractor.accesswidener")

fun makePublic(access: Int) = (access and (Opcodes.ACC_PRIVATE or Opcodes.ACC_PROTECTED).inv()) or Opcodes.ACC_PUBLIC

fun widenJar(input: File, output: File, widener: File) {
    val classes = mutableSetOf<String>()
    val members = mutableSetOf<String>()
    widener.readLines().drop(1)
        .map { it.substringBefore('#').trim() }
        .filter { it.isNotEmpty() }
        .forEach { line ->
            val parts = line.split(Regex("\\s+"))
            require(parts[0] == "accessible") { "Unsupported access widener line: $line" }
            when (parts[1]) {
                "class" -> classes += parts[2]
                "method", "field" -> members += "${parts[1]} ${parts[2]} ${parts[3]} ${parts[4]}"
                else -> error("Unsupported access widener line: $line")
            }
        }

    ZipFile(input).use { zip ->
        ZipOutputStream(output.outputStream().buffered()).use { out ->
            for (entry in zip.entries()) {
                if (entry.isDirectory || entry.name.startsWith("META-INF/") && Regex(".*\\.(SF|RSA|DSA|EC)$").matches(entry.name)) continue
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                out.putNextEntry(ZipEntry(entry.name))
                if (entry.name == "META-INF/MANIFEST.MF") {
                    out.write("Manifest-Version: 1.0\n".toByteArray())
                } else if (entry.name.endsWith(".class")) {
                    val writer = ClassWriter(0)
                    var owner = ""
                    ClassReader(bytes).accept(object : ClassVisitor(Opcodes.ASM9, writer) {
                        override fun visit(
                            version: Int, access: Int, name: String, signature: String?,
                            superName: String?, interfaces: Array<String>?
                        ) {
                            owner = name
                            super.visit(version, if (name in classes) makePublic(access) else access, name, signature, superName, interfaces)
                        }

                        override fun visitInnerClass(name: String, outerName: String?, innerName: String?, access: Int) {
                            super.visitInnerClass(name, outerName, innerName, if (name in classes) makePublic(access) else access)
                        }

                        override fun visitMethod(
                            access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<String>?
                        ): MethodVisitor? {
                            val widened = "method $owner $name $descriptor" in members
                            return super.visitMethod(if (widened) makePublic(access) else access, name, descriptor, signature, exceptions)
                        }

                        override fun visitField(
                            access: Int, name: String, descriptor: String, signature: String?, value: Any?
                        ): FieldVisitor? {
                            val widened = "field $owner $name $descriptor" in members
                            return super.visitField(if (widened) makePublic(access) else access, name, descriptor, signature, value)
                        }
                    }, 0)
                    out.write(writer.toByteArray())
                } else {
                    out.write(bytes)
                }
                out.closeEntry()
            }
        }
    }
}

val prepareMinecraft by tasks.registering {
    val bundle = mcDir.map { it.file("server-bundle.jar").asFile }
    val widenedJar = mcDir.map { it.file("server-widened.jar").asFile }
    val libsDir = mcDir.map { it.dir("libs").asFile }
    inputs.property("minecraftVersion", minecraftVersion)
    inputs.file(accessWidener)
    outputs.file(widenedJar)
    outputs.dir(libsDir)

    doLast {
        val dir = mcDir.get().asFile
        dir.mkdirs()
        val bundleFile = bundle.get()
        if (!bundleFile.exists()) {
            val manifest = groovy.json.JsonSlurper().parseText(
                URI("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").toURL().readText()
            ) as Map<*, *>
            val versionUrl = (manifest["versions"] as List<*>)
                .map { it as Map<*, *> }
                .first { it["id"] == minecraftVersion }["url"] as String
            val version = groovy.json.JsonSlurper().parseText(URI(versionUrl).toURL().readText()) as Map<*, *>
            val serverUrl = ((version["downloads"] as Map<*, *>)["server"] as Map<*, *>)["url"] as String
            URI(serverUrl).toURL().openStream().use { input -> bundleFile.outputStream().use { input.copyTo(it) } }
        }

        val libs = libsDir.get()
        libs.deleteRecursively()
        libs.mkdirs()
        val inner = File(dir, "server-vanilla.jar")
        ZipFile(bundleFile).use { zip ->
            for (entry in zip.entries()) {
                val name = entry.name
                val target = when {
                    name == "META-INF/versions/$minecraftVersion/server-$minecraftVersion.jar" -> inner
                    name.startsWith("META-INF/libraries/") && name.endsWith(".jar") -> File(libs, name.substringAfterLast('/'))
                    else -> continue
                }
                zip.getInputStream(entry).use { input -> target.outputStream().use { input.copyTo(it) } }
            }
        }
        widenJar(inner, widenedJar.get(), accessWidener)
    }
}

val minecraft = files(
    mcDir.map { it.file("server-widened.jar") },
    fileTree(mcDir.map { it.dir("libs") }) { include("*.jar") }
).builtBy(prepareMinecraft)

dependencies {
    compileOnly(minecraft)
    implementation("net.fabricmc:sponge-mixin:${project.property("mixin_version")}")
    implementation(kotlin("reflect"))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(targetJavaVersion)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(JvmTarget.fromTarget(targetJavaVersion.toString()))
}

tasks.register<JavaExec>("extract") {
    dependsOn(prepareMinecraft)
    group = "application"
    description = "Starts the vanilla server with the extractor mixins and writes the JSON output."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("de.snowii.extractor.launch.Launch")
    workingDir = file("run").also { it.mkdirs() }
    systemProperty("extractor.mc.dir", mcDir.get().asFile.absolutePath)
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    jvmArgs("-Xmx4G")
}

// IntelliJ sync doesn't run tasks, so generate the Minecraft jars during sync if they're missing
if (System.getProperty("idea.sync.active") == "true" && !mcDir.get().file("server-widened.jar").asFile.exists()) {
    prepareMinecraft.get().let { task -> task.actions.forEach { it.execute(task) } }
}
