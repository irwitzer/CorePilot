package com.oppzippy.openscq30.gradle

import java.io.File
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations

abstract class GenerateUniffiBindingsTask @Inject constructor(
    private val execOps: ExecOperations,
) : DefaultTask() {
    @get:Input
    abstract val rustAbi: Property<String>

    @get:Input
    abstract val cargoProfile: Property<String>

    @get:Input
    abstract val rustWorkspaceDirectory: Property<File>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        execOps.exec {
            workingDir = rustWorkspaceDirectory.get()
            commandLine(
                "cargo",
                "run",
                "--bin",
                "uniffi-bindgen",
                "--",
                "generate",
                "--library",
                "./target/${rustAbi.get()}/${cargoProfile.get()}/libopenscq30_android.so",
                "--language",
                "kotlin",
                "--out-dir",
                outputDirectory.get().asFile.absolutePath,
                // Cargo metadata locates the crate's uniffi.toml. --config is for global overrides.
                "--no-format",
            )
        }
    }
}
