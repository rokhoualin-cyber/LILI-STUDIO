package com.example.data.iptv

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe, host-scoped in-memory CookieJar so IPTV servers, Stalker portals,
 * and WAF/CDN redirects preserve session cookies without leaking cookies across hosts.
 */
class SessionCookieJar : CookieJar {

    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host.lowercase()
        val bucket = store.getOrPut(host) { mutableListOf() }
        val now = System.currentTimeMillis()
        synchronized(bucket) {
            bucket.removeAll { it.expiresAt < now }
            for (incoming in cookies) {
                bucket.removeAll { it.name == incoming.name && it.path == incoming.path }
                if (incoming.expiresAt >= now) {
                    bucket.add(incoming)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host.lowercase()
        val bucket = store[host] ?: return emptyList()
        val now = System.currentTimeMillis()
        synchronized(bucket) {
            bucket.removeAll { it.expiresAt < now }
            return bucket.filter { it.matches(url) }
        }
    }

    fun cookieHeaderFor(url: HttpUrl): String {
        val cookies = loadForRequest(url)
        if (cookies.isEmpty()) return ""
        return cookies.joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun clear() {
        store.clear()
    }
}
