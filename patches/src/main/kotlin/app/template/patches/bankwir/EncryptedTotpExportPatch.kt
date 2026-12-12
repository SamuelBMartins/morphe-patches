package app.template.patches.bankwir

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.mutableClassDefBy

private const val EXPORT = "Lapp/template/extension/bankwir/EncryptedTotpExport;"

@Suppress("unused")
val encryptedTotpExportPatch = patch(
    name = "Export encrypted TOTP backup",
    description = "Offers a password-encrypted offline authenticator backup when displaying a passcode.",
    default = false,
) {
    compatibleWith(Compatibility(
        name = "Bank WIR",
        packageName = "ch.wir.ebanking",
        targets = listOf(AppTarget(version = "1.25.0")),
    ))
    extendWith("extensions/extension.mpe")

    execute {
        val activity = mutableClassDefBy(
            "Lch/ti8m/bankingsuite/android/cyanicruntime/CyanicRuntimeActivity;",
        ).methods.single {
            it.name == "onCreate" && it.parameterTypes == listOf("Landroid/os/Bundle;")
        }
        // Register the screen after its superclass has initialized the Activity.
        activity.addInstruction(1, "invoke-static/range {p0 .. p0}, $EXPORT->attach(Landroid/app/Activity;)V")

        val generator = mutableClassDefBy("Lcom/futurae/sdk/b0/e;").methods.single {
            it.name == "b" && it.parameterTypes == listOf("Ljava/lang/String;") &&
                it.returnType == "Lcom/futurae/sdk/model/CurrentTotp;"
        }
        // Capture the effective key before the SDK overwrites the parameter register.
        generator.addInstruction(0, "invoke-static/range {p0 .. p0}, $EXPORT->offer(Ljava/lang/String;)V")
    }
}
