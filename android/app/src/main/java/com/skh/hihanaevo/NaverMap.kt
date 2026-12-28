package com.skh.hihanaevo

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

/**
 * 네이버 지도 앱 열기(2026-12-22). 네이버의 길찾기 링크(nmap://route)는 도착지 좌표가 꼭 있어야 하는데 앱엔 장소 이름만 있어,
 * 이름으로 찾은 결과를 열고 길찾기는 네이버 지도에서 누릅니다. 이름을 좌표로 바꾸는 것은 API 키가 필요하고, 같은 이름의 다른
 * 지점으로 안내할 수 있어 쓰지 않습니다. 앱이 없으면 네이버 지도 웹.
 */
object NaverMap {
    private const val PACKAGE = "com.nhn.android.nmap"

    private fun encode(s: String) = URLEncoder.encode(s.trim(), "UTF-8").replace("+", "%20")

    /** [appId] 는 네이버 지도가 요구하는 부르는 앱의 ID. */
    fun appUrl(place: String, appId: String) = "nmap://search?query=${encode(place)}&appname=${encode(appId)}"

    fun webUrl(place: String) = "https://map.naver.com/p/search/${encode(place)}"

    fun open(context: Context, place: String) {
        fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(view(appUrl(place, context.packageName)).setPackage(PACKAGE))
        } catch (_: ActivityNotFoundException) {
            runCatching { context.startActivity(view(webUrl(place))) }
        }
    }
}
