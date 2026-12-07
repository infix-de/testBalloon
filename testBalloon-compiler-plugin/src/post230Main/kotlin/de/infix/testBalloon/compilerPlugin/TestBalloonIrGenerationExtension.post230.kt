package de.infix.testBalloon.compilerPlugin

import org.jetbrains.kotlin.backend.jvm.ir.fileParent
import org.jetbrains.kotlin.config.fileMappingTracker
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.path
import java.io.File

context(transformer: ModuleTransformer)
actual fun registerReference(entryPointFile: IrFile, referencedDeclaration: IrDeclarationWithName) {
    transformer.pluginContext.recordLookup(referencedDeclaration, entryPointFile)
    transformer.configuration.compilerConfiguration.fileMappingTracker?.recordSourceReferencedByCompilerPlugin(
        File(referencedDeclaration.fileParent.path)
    )
}
