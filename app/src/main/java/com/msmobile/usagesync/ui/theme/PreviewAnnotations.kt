package com.msmobile.usagesync.ui.theme

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/** Light + dark phone preview; the device every screenshot test renders on. */
@Preview(name = "Phone", device = "id:pixel_9", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Phone", device = "id:pixel_9", uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class PreviewPhone

/**
 * [PreviewPhone] stretched to [PREVIEW_PHONE_TALL_HEIGHT_DP], for screenshot tests of scrolling
 * screens: the image shows all the content, so a change further down still alters the reference.
 */
@Preview(name = "PhoneTall", device = "id:pixel_9", heightDp = PREVIEW_PHONE_TALL_HEIGHT_DP, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "PhoneTall", device = "id:pixel_9", heightDp = PREVIEW_PHONE_TALL_HEIGHT_DP, uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class PreviewPhoneTall

/** Large-screen layout check. */
@Preview(name = "Foldable", device = "spec:parent=pixel_9_pro_fold,orientation=landscape", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Foldable", device = "spec:parent=pixel_9_pro_fold,orientation=landscape", uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class PreviewFoldable

const val PREVIEW_PHONE_TALL_HEIGHT_DP = 1500
