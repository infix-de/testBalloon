package de.infix.testBalloon.compilerPlugin

import org.jetbrains.kotlin.backend.common.lower.createIrBuilder
import org.jetbrains.kotlin.ir.builders.irAnnotation
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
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
    val irBuiltIns = transformer.pluginContext.irBuiltIns
    val irClassSymbol = transformer.irConstructorCall(irTargetSymbol.owner, irAnnotationClassSymbol).symbol

    annotations +=
        irBuiltIns.createIrBuilder(irTargetSymbol).irAnnotation(irClassSymbol, emptyList()).apply {
            annotationArguments.forEachIndexed { index, annotationArgument ->
                arguments[index] = annotationArgument
            }
        }
}

actual val defaultPropertyAccessor: IrDeclarationOrigin
    get() = IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR
