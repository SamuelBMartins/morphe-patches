package app.template.patches.webtoon.ads

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode

// 26.121.2 obfuscates class names too. Source filenames survive, including on coroutine
// classes, so pair them with signatures and the existing Unit return instead of R8 names.
internal class SuspendAdFingerprint(source: String, parameters: List<String>, name: String? = null) : Fingerprint(
    name = name,
    returnType = "Ljava/lang/Object;",
    parameters = parameters,
    custom = { _, classDef -> classDef.sourceFile == source },
    filters = listOf(fieldAccess(type = "Lkotlin/Unit;")),
)

internal val modernHomePremiumAd = SuspendAdFingerprint("HomePremiumAdLoader.kt", listOf("L"))
internal val modernHomeMidAd = SuspendAdFingerprint("HomeMidAdLoader.kt", listOf("L"))
internal val modernMoreAd = SuspendAdFingerprint("MoreAdLoader.kt", listOf("Landroid/view/ViewGroup;", "L"))
internal val modernViewerEndAd = SuspendAdFingerprint("GfpViewerEndAdLoader.kt", listOf("L"))
internal val modernViewerTopAd = SuspendAdFingerprint("GfpViewerTopAdManager.kt", listOf("Landroid/view/ViewGroup;", "L"))

internal object ModernEpisodeListAdFingerprint : Fingerprint(
    name = "invokeSuspend",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(string("EpisodeListAdLoader"), fieldAccess(type = "Lkotlin/Unit;")),
)

internal object ModernSplashAdFingerprint : Fingerprint(
    name = "invokeSuspend",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/Object;"),
    custom = { _, classDef -> classDef.sourceFile == "SplashActivity.kt" },
    filters = listOf(
        methodCall(parameters = listOf("Landroid/content/Context;"), returnType = "Landroid/content/pm/PackageInfo;"),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
        string("[SplashActivity] WebView is not available: "),
    ),
)

// Both promotion callers already discard null intents. The shared activity factory replaces
// the manager's old helper, which R8 has now inlined into the callers.
internal object ModernPromotionIntentFingerprint : Fingerprint(
    returnType = "Landroid/content/Intent;",
    parameters = listOf("Landroid/content/Context;", "I", "Ljava/lang/String;"),
    custom = { _, classDef -> classDef.sourceFile == "InAppPromotionActivity.kt" },
    filters = listOf(string("url"), string("promotionNo")),
)
