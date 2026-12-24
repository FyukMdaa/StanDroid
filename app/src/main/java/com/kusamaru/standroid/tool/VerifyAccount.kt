package com.kusamaru.standroid.tool

import android.content.Context
import androidx.preference.PreferenceManager

/** 保存済みセッションの有無。セッションの有効性はAPIへのアクセス時に確認する。 */
fun hasUserSession(context: Context?): Boolean {
    val prefSetting = PreferenceManager.getDefaultSharedPreferences(context)
    return !prefSetting.getString("user_session", null).isNullOrBlank()
}

/**
 * ログインしないで利用する設定が有効かどうか確認する関数。有効時はtrue
 * @param context Context
 * @return 有効時はtrueです
 * */
fun isNotLoginMode(context: Context?): Boolean {
    val prefSetting = PreferenceManager.getDefaultSharedPreferences(context)
    return prefSetting.getBoolean("setting_no_login", false)
}

/**
 * isNotLoginMode()の反転版。ログインする場合はtrue
 * */
fun isLoginMode(context: Context?): Boolean {
    return !isNotLoginMode(context)
}