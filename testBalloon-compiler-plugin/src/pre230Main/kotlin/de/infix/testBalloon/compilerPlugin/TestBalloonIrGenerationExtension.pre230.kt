package de.infix.testBalloon.compilerPlugin

import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFile

context(transformer: ModuleTransformer)
actual fun registerReference(entryPointFile: IrFile, referencedDeclaration: IrDeclarationWithName) {
}
