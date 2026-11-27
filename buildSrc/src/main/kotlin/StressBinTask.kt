import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import com.ranobe.audioreader.tts.bin.StressBin

abstract class StressBinTask : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val json: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val eyo: RegularFileProperty
    @get:OutputDirectory abstract val outDir: DirectoryProperty

    @TaskAction fun run() {
        val output = outDir.get().file("silero/stress.bin").asFile
        output.parentFile.mkdirs()
        output.writeBytes(StressBin.write(json.get().asFile.readText(), eyo.get().asFile.readLines().asSequence()))
    }
}
