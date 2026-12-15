package app.template.patches.glass

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.patch

private object MainActivityOnCreate : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/app/watchwhile/MainActivity;",
    name = "onCreate",
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;")
)

@Suppress("unused")
val glassNavPatch = patch(
    name = "Glass navigation bar",
    description = "Floating glass bottom bar.",
    default = true
) {
    compatibleWith(
        Compatibility(
            name = "YouTube",
            packageName = "com.google.android.youtube",
            apkFileType = ApkFileType.APK,
            appIconColor = 0xFF0033,
            targets = listOf(AppTarget(version = null, isExperimental = true))
        )
    )

    extendWith("extensions/extension.mpe")

    execute {
        MainActivityOnCreate.method.addInstructions(
            0,
            "invoke-static/range { p0 .. p0 }, Lapp/template/extension/GlassNav;->init(Landroid/app/Activity;)V"
        )
    }
}
