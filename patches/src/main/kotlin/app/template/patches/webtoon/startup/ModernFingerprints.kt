package app.template.patches.webtoon.startup

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.InstructionLocation.MatchAfterWithin
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode

// The enum and its fields are renamed in 26.121.2, but the serialized tab names remain.
internal object SubscribedTabInitializerFingerprint : Fingerprint(
    name = "<clinit>",
    custom = { _, classDef -> classDef.sourceFile == "MainTab.kt" },
    filters = listOf(string("MY_FAVORITES"), opcode(Opcode.SPUT_OBJECT, MatchAfterWithin(10))),
)

internal object ModernBuildMainScreenIntentFingerprint : Fingerprint(
    returnType = "Landroid/content/Intent;",
    parameters = listOf("L"),
    filters = listOf(string("fromChurnCarePush")),
)

internal object ModernResolveLaunchSubTabFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf("Landroid/content/Intent;"),
    custom = { _, classDef -> classDef.sourceFile == "MainTabPresenter.java" },
    filters = listOf(
        string("sub_tab"),
        methodCall(definingClass = "Landroid/text/TextUtils;", name = "isEmpty", location = MatchAfterWithin(3)),
        // The absent-extra branch calls the selected tab's default before assigning the target.
        methodCall(parameters = emptyList(), returnType = "L", location = MatchAfterWithin(3)),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
    ),
)
