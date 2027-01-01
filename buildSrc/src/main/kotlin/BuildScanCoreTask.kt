import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations

/** Compiles the shared C++ scan core into libscanner_core.a for one iOS SDK. OpenCV itself is linked by the app. */
@CacheableTask
abstract class BuildScanCoreTask @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    /** .cpp files are compiled; headers are listed so a change to one triggers a rebuild. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** iphoneos or iphonesimulator. */
    @get:Input
    abstract val sdk: Property<String>

    @get:Input
    abstract val openCvVersion: Property<String>

    /** Folder holding opencv2.framework; its content is fixed by [openCvVersion]. */
    @get:Internal
    abstract val openCvDir: DirectoryProperty

    /** Holds lib and include for this SDK. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val tesseractDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun build() {
        val out = outputDir.get().asFile.apply { deleteRecursively(); mkdirs() }
        val suffix = if (sdk.get() == "iphonesimulator") "-simulator" else ""
        val cpp = sources.files.filter { it.extension == "cpp" }
        val includes = sources.files.filter { it.extension == "h" }.map { "-I${it.parent}" }.distinct() + "-I${tesseractDir.get().asFile.path}/include"
        val objects = cpp.map { file ->
            out.resolve("${file.nameWithoutExtension}.o").also { obj ->
                exec.exec {
                    commandLine(
                        listOf("xcrun", "--sdk", sdk.get(), "clang++", "-target", "arm64-apple-ios15.0$suffix") +
                            listOf("-std=c++17", "-O2", "-Wall", "-Wextra", "-F", openCvDir.get().asFile.path) +
                            includes + listOf("-c", file.path, "-o", obj.path),
                    )
                }
            }
        }
        exec.exec {
            commandLine(
                listOf("xcrun", "--sdk", sdk.get(), "libtool", "-static", "-o", out.resolve("libscanner_core.a").path) +
                    objects.map { it.path },
            )
        }
    }
}
