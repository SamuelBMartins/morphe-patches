package app.template.patches.webtoon.ads

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.template.patches.shared.Constants.COMPATIBILITY_WEBTOON
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

@Suppress("unused")
val hideAdsPatch = bytecodePatch(
    name = "Hide ads",
    description = "Hides the ad on the splash screen and the display ads on the Home tab, " +
            "the More tab, the episode list of a series, " +
            "and the top and the end of the episode viewer. " +
            "Rewarded ads can still be watched to earn coins or unlock episodes.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_WEBTOON)

    execute {
        // The splash availability check is now inlined into its coroutine. Replace only
        // its lookup result so the existing skip branch still signals startup completion.
        SplashAdFingerprint.let { fingerprint ->
            val index = fingerprint.instructionMatches[1].index
            val register = fingerprint.method.getInstruction<OneRegisterInstruction>(index).registerA
            fingerprint.method.replaceInstruction(index, "const/4 v$register, 0x0")
        }
        // Requests moved into suspend loaders in 26.121.2. Complete them with Unit before
        // they request or attach ads. ViewerEnd is shared by vertical and branded viewers.
        listOf(
            homePremiumAd,
            homeMidAd,
            moreAd,
            EpisodeListAdFingerprint,
            viewerEndAd,
            viewerTopAd,
        ).forEach { fingerprint ->
            val unit = fingerprint.method.getInstruction<ReferenceInstruction>(
                fingerprint.instructionMatches.last().index,
            ).reference as FieldReference
            fingerprint.method.addInstructions(0, "sget-object v0, $unit\nreturn-object v0")
        }
    }
}
