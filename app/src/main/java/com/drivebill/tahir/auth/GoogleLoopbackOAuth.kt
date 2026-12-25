package com.drivebill.tahir.auth

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.google.gson.JsonParser
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class GoogleAuthResult(
    val email: String,
    val displayName: String,
    val accessToken: String,
    val refreshToken: String
)

object GoogleLoopbackOAuth {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private const val SCOPES = "openid email profile https://www.googleapis.com/auth/drive.file"

    suspend fun signInWithBrowser(
        context: Context,
        clientId: String,
        clientSecret: String
    ): Result<GoogleAuthResult> = withContext(Dispatchers.IO) {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Google OAuth Client ID/Secret not set yet. Save it once in DriveBill Admin -> Settings.")
            )
        }
        var server: ServerSocket? = null
        try {
            server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
            server.soTimeout = 180_000
            val port = server.localPort
            val redirectUri = "http://127.0.0.1:$port"

            val verifierBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val codeVerifier = Base64.encodeToString(verifierBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII))
            val codeChallenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

            val authUrl = "https://accounts.google.com/o/oauth2/v2/auth" +
                "?client_id=${URLEncoder.encode(clientId.trim(), "UTF-8")}" +
                "&redirect_uri=${URLEncoder.encode(redirectUri, "UTF-8")}" +
                "&response_type=code" +
                "&scope=${URLEncoder.encode(SCOPES, "UTF-8")}" +
                "&access_type=offline" +
                "&prompt=consent" +
                "&code_challenge=$codeChallenge" +
                "&code_challenge_method=S256"

            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }

            val socket = server.accept()
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val requestLine = reader.readLine().orEmpty()
            val code = Regex("[?&]code=([^&\\s]+)").find(requestLine)?.groupValues?.get(1)?.let {
                java.net.URLDecoder.decode(it, "UTF-8")
            }

            val html = if (!code.isNullOrBlank()) {
                "<!DOCTYPE html><html><head><meta charset='UTF-8'>" +
                    "<meta http-equiv='refresh' content='0;url=drivebill://auth-done'>" +
                    "<script>window.location.replace('drivebill://auth-done');</script>" +
                    "</head><body style='font-family:sans-serif;text-align:center;padding:48px;background:#F4F7FB;color:#0B1938'>" +
                    "<h2>DriveBill Connected</h2><p>Redirecting back to DriveBill...</p>" +
                    "<a href='drivebill://auth-done' style='display:inline-block;margin-top:16px;padding:12px 24px;background:#1D4ED8;color:#fff;border-radius:10px;text-decoration:none;font-weight:bold'>Open DriveBill</a>" +
                    "</body></html>"
            } else {
                "<!DOCTYPE html><html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>Login Cancelled</h2><a href='drivebill://auth-done'>Return to DriveBill</a></body></html>"
            }
            val crlf = "\r\n"
            val resp = "HTTP/1.1 200 OK" + crlf +
                "Content-Type: text/html; charset=UTF-8" + crlf +
                "Content-Length: ${html.toByteArray(Charsets.UTF_8).size}" + crlf +
                "Connection: close" + crlf + crlf + html
            socket.getOutputStream().write(resp.toByteArray(Charsets.UTF_8))
            socket.getOutputStream().flush()
            socket.close()

            if (code.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Google Sign-In was cancelled."))
            }

            val tokenBody = FormBody.Builder()
                .add("code", code)
                .add("client_id", clientId.trim())
                .add("client_secret", clientSecret.trim())
                .add("redirect_uri", redirectUri)
                .add("grant_type", "authorization_code")
                .add("code_verifier", codeVerifier)
                .build()

            val tokenReq = Request.Builder().url("https://oauth2.googleapis.com/token").post(tokenBody).build()
            val tokenJson = http.newCall(tokenReq).execute().use { res ->
                val str = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@withContext Result.failure(IllegalStateException("Token exchange failed: ${res.code}"))
                JsonParser.parseString(str).asJsonObject
            }
            val accessToken = tokenJson.get("access_token")?.asString.orEmpty()
            val refreshToken = tokenJson.get("refresh_token")?.asString.orEmpty()
            if (accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Missing access token."))
            }

            val userReq = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v2/userinfo")
                .addHeader("Authorization", "Bearer $accessToken")
                .build()
            val userObj = http.newCall(userReq).execute().use { res ->
                JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
            }
            val email = userObj.get("email")?.asString.orEmpty()
            val name = userObj.get("name")?.asString ?: email.substringBefore("@")
            withContext(Dispatchers.Main) {
                runCatching {
                    val backIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    if (backIntent != null) context.startActivity(backIntent)
                }
            }
            Result.success(GoogleAuthResult(email, name, accessToken, refreshToken))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { server?.close() }
        }
    }

    suspend fun refreshAccessToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String
    ): String? = withContext(Dispatchers.IO) {
        if (clientId.isBlank() || clientSecret.isBlank() || refreshToken.isBlank()) return@withContext null
        try {
            val body = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("client_secret", clientSecret.trim())
                .add("refresh_token", refreshToken)
                .add("grant_type", "refresh_token")
                .build()
            val req = Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject.get("access_token")?.asString
            }
        } catch (_: Exception) {
            null
        }
    }
}
