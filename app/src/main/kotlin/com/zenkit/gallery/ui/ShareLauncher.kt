package com.zenkit.gallery.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.zenkit.gallery.domain.ShareIntentBuilder
import com.zenkit.gallery.domain.ShareTarget

/**
 * 把 [ShareTarget] 列表转成系统分享选择器 Intent：
 * 授予目标应用临时读取权限，并通过 ClipData 覆盖多选 URIs；无有效项时返回 null。
 */
fun buildShareChooser(context: Context, targets: List<ShareTarget>): Intent? {
    val spec = ShareIntentBuilder.build(targets) ?: return null
    val uris = spec.uris.map(Uri::parse)
    val send = Intent(spec.action).apply {
        type = spec.mimeType
        if (spec.action == ShareIntentBuilder.ACTION_SEND) {
            putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        clipData = ClipData.newUri(context.contentResolver, spec.title, uris.first()).also { clip ->
            uris.drop(1).forEach { uri -> clip.addItem(ClipData.Item(uri)) }
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, spec.title)
}
