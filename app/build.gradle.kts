import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "shree.office"
    compileSdk = 36

    defaultConfig {
        applicationId = "shree.office"
        minSdk = 26
        targetSdk = 34
        versionCode = (project.findProperty("appVersionCode") as? String)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("appVersionName") as? String) ?: "0.0.1"
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        jniLibs {
            // Compress native .so libraries inside the APK to dramatically reduce APK download size
            useLegacyPackaging = true
        }
    }
}

configurations.all {
    resolutionStrategy {
        force(
            "org.jetbrains.kotlin:kotlin-stdlib:2.0.20",
            "org.jetbrains.kotlin:kotlin-stdlib-common:2.0.20",
            "org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.0.20",
            "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.0.20"
        )
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("app.opendocument:odr-core-android:7.12.3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    testImplementation("junit:junit:4.13.2")
}

// Strips trailing non-SHF_ALLOC debug/symtab sections (.debug*, .symtab, .strtab) from ELF32/ELF64 .so files
// when the build environment does not provide Android NDK llvm-strip. Keeps all PT_LOAD bytes verbatim.
private fun stripTrailingElfDebugSections(soFile: File) {
    if (!soFile.isFile || soFile.length() < 64L) return
    val header = ByteArray(64)
    RandomAccessFile(soFile, "r").use { raf -> raf.readFully(header) }
    if (header[0] != 0x7f.toByte() || header[1] != 'E'.code.toByte() ||
        header[2] != 'L'.code.toByte() || header[3] != 'F'.code.toByte()
    ) return
    val elfClass = header[4].toInt() and 0xff // 1 = ELF32, 2 = ELF64
    val elfData = header[5].toInt() and 0xff  // 1 = little-endian
    if ((elfClass != 1 && elfClass != 2) || elfData != 1) return

    val hBuf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
    val eShoff: Long
    val eShentsize: Int
    val eShnum: Int
    val eShstrndx: Int
    if (elfClass == 2) {
        eShoff = hBuf.getLong(40)
        eShentsize = hBuf.getShort(58).toInt() and 0xffff
        eShnum = hBuf.getShort(60).toInt() and 0xffff
        eShstrndx = hBuf.getShort(62).toInt() and 0xffff
    } else {
        eShoff = hBuf.getInt(32).toLong() and 0xffffffffL
        eShentsize = hBuf.getShort(46).toInt() and 0xffff
        eShnum = hBuf.getShort(48).toInt() and 0xffff
        eShstrndx = hBuf.getShort(50).toInt() and 0xffff
    }
    if (eShoff <= 0L || eShentsize <= 0 || eShnum <= 0 || eShstrndx >= eShnum) return
    val shTableSize = eShentsize.toLong() * eShnum
    if (eShoff + shTableSize > soFile.length()) return

    val rawShTable = ByteArray(shTableSize.toInt())
    RandomAccessFile(soFile, "r").use { raf ->
        raf.seek(eShoff)
        raf.readFully(rawShTable)
    }

    data class SectionEntry(
        val index: Int,
        val raw: ByteArray,
        val nameOffset: Int,
        val type: Int,
        val flags: Long,
        val offset: Long,
        val size: Long,
        val link: Int,
        var name: String = ""
    )

    val entries = ArrayList<SectionEntry>(eShnum)
    for (i in 0 until eShnum) {
        val raw = rawShTable.copyOfRange(i * eShentsize, (i + 1) * eShentsize)
        val sb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        if (elfClass == 2) {
            entries.add(
                SectionEntry(
                    index = i, raw = raw,
                    nameOffset = sb.getInt(0), type = sb.getInt(4),
                    flags = sb.getLong(8), offset = sb.getLong(24),
                    size = sb.getLong(32), link = sb.getInt(40)
                )
            )
        } else {
            entries.add(
                SectionEntry(
                    index = i, raw = raw,
                    nameOffset = sb.getInt(0), type = sb.getInt(4),
                    flags = sb.getInt(8).toLong() and 0xffffffffL,
                    offset = sb.getInt(16).toLong() and 0xffffffffL,
                    size = sb.getInt(20).toLong() and 0xffffffffL,
                    link = sb.getInt(24)
                )
            )
        }
    }

    val shStrEntry = entries[eShstrndx]
    val shStrBytes = ByteArray(shStrEntry.size.toInt())
    RandomAccessFile(soFile, "r").use { raf ->
        raf.seek(shStrEntry.offset)
        raf.readFully(shStrBytes)
    }
    for (e in entries) {
        if (e.nameOffset in shStrBytes.indices) {
            var end = e.nameOffset
            while (end < shStrBytes.size && shStrBytes[end] != 0.toByte()) end++
            e.name = String(shStrBytes, e.nameOffset, end - e.nameOffset, Charsets.US_ASCII)
        }
    }

    fun shouldDrop(e: SectionEntry): Boolean =
        (e.flags and 2L) == 0L && (e.name.startsWith(".debug") || e.name == ".symtab" || e.name == ".strtab")

    val droppedIndices = entries.filter(::shouldDrop).map { it.index }.toSet()
    if (droppedIndices.isEmpty()) return

    val minDroppedOffset = entries.filter { it.index in droppedIndices }.minOf { it.offset }
    // Verify no kept section (except .shstrtab which we relocate) overlaps or sits after the dropped debug block
    val kept = entries.filter { it.index !in droppedIndices }
    for (e in kept) {
        if (e.index == eShstrndx || e.type == 0 || e.type == 8) continue // SHT_NULL or SHT_NOBITS
        if (e.offset + e.size > minDroppedOffset) return
    }

    // Build index remap for sh_link validation
    val indexMap = HashMap<Int, Int>()
    kept.forEachIndexed { newIdx, e -> indexMap[e.index] = newIdx }
    for (e in kept) {
        if (e.link != 0 && e.link in droppedIndices) return
    }

    val newShStrIdx = indexMap[eShstrndx] ?: return
    val newShStrOffset = minDroppedOffset
    val alignPad = ((8L - ((newShStrOffset + shStrBytes.size.toLong()) % 8L)) % 8L)
    val newShoff = newShStrOffset + shStrBytes.size.toLong() + alignPad

    val tempFile = File(soFile.parentFile, "${soFile.name}.strip_tmp")
    try {
        RandomAccessFile(soFile, "r").use { src ->
            RandomAccessFile(tempFile, "rw").use { dst ->
                dst.setLength(0L)
                // Copy everything before first dropped debug section verbatim (all PT_LOAD segments stay untouched)
                val buf = ByteArray(256 * 1024)
                var remaining = minDroppedOffset
                while (remaining > 0L) {
                    val toRead = minOf(remaining, buf.size.toLong()).toInt()
                    val n = src.read(buf, 0, toRead)
                    if (n <= 0) error("Unexpected EOF while stripping ${soFile.name}")
                    dst.write(buf, 0, n)
                    remaining -= n
                }
                // Append preserved .shstrtab and optional alignment padding
                dst.write(shStrBytes)
                if (alignPad > 0L) dst.write(ByteArray(alignPad.toInt()))
                // Write updated section headers
                for (e in kept) {
                    val rawCopy = e.raw.copyOf()
                    val sb = ByteBuffer.wrap(rawCopy).order(ByteOrder.LITTLE_ENDIAN)
                    val newLink = if (e.link == 0) 0 else indexMap[e.link] ?: 0
                    if (elfClass == 2) {
                        if (e.index == eShstrndx) sb.putLong(24, newShStrOffset)
                        sb.putInt(40, newLink)
                    } else {
                        if (e.index == eShstrndx) sb.putInt(16, newShStrOffset.toInt())
                        sb.putInt(24, newLink)
                    }
                    dst.write(rawCopy)
                }
                // Patch ELF header e_shoff, e_shnum, e_shstrndx
                dst.seek(0L)
                val patchedHeader = header.copyOf()
                val pb = ByteBuffer.wrap(patchedHeader).order(ByteOrder.LITTLE_ENDIAN)
                if (elfClass == 2) {
                    pb.putLong(40, newShoff)
                    pb.putShort(60, kept.size.toShort())
                    pb.putShort(62, newShStrIdx.toShort())
                } else {
                    pb.putInt(32, newShoff.toInt())
                    pb.putShort(48, kept.size.toShort())
                    pb.putShort(50, newShStrIdx.toShort())
                }
                dst.write(patchedHeader)
            }
        }
        val beforeMb = soFile.length() / (1024.0 * 1024.0)
        if (tempFile.renameTo(soFile)) {
            val afterMb = soFile.length() / (1024.0 * 1024.0)
            logger.lifecycle(String.format("Stripped debug info from %s: %.1f MB -> %.1f MB", soFile.name, beforeMb, afterMb))
        }
    } finally {
        if (tempFile.exists()) tempFile.delete()
    }
}

tasks.configureEach {
    if (name == "stripDebugDebugSymbols" || name == "stripReleaseDebugSymbols") {
        doLast {
            outputs.files.forEach { outRoot ->
                outRoot.walkTopDown().filter { it.isFile && it.extension == "so" }.forEach { soFile ->
                    if (soFile.length() > 5L * 1024L * 1024L) {
                        stripTrailingElfDebugSections(soFile)
                    }
                }
            }
        }
    }
}
