package de.infix.testBalloon.compilerPlugin

import org.jetbrains.kotlin.ir.declarations.IrMutableAnnotationContainer
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol

context(transformer: ModuleTransformer)
actual fun IrMutableAnnotationContainer.addAnnotation(
    irTargetSymbol: IrSymbol,
    irAnnotationClassSymbol: IrClassSymbol,
    vararg annotationArguments: IrExpression
) {
    annotations += transformer.irConstructorCall(irTargetSymbol.owner, irAnnotationClassSymbol, *annotationArguments)
}
