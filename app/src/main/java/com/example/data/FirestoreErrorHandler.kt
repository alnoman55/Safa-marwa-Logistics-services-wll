package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String,
): Nothing {
    val auth = Firebase.auth
    val currentUser = auth.currentUser
    val providerInfo = JSONArray().apply {
        currentUser?.providerData?.forEach { profile ->
            put(
                JSONObject().apply {
                    put("providerId", profile.providerId)
                    put("email", profile.email ?: JSONObject.NULL)
                    put("displayName", profile.displayName ?: JSONObject.NULL)
                }
            )
        }
    }
    val payload = JSONObject().apply {
        put("error", error.message ?: error.javaClass.simpleName)
        put("operationType", operationType.name)
        put("path", path)
        put("userId", currentUser?.uid ?: JSONObject.NULL)
        put("email", currentUser?.email ?: JSONObject.NULL)
        put("emailVerified", currentUser?.isEmailVerified ?: false)
        put("providerInfo", providerInfo)
    }
    Log.e("FirestoreError", payload.toString(), error)
    throw error
}

fun findFirestoreException(error: Throwable): FirebaseFirestoreException? =
    generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()

fun userFriendlyFirestoreMessage(error: Throwable, fallback: String): String {
    val fsError = findFirestoreException(error) ?: return error.localizedMessage ?: fallback
    return when (fsError.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Access denied. Please connect the authorized Google account for Cloud Sync."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Cloud Sync session expired. Please reconnect your Google account."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Cloud Sync is temporarily unavailable. Check your internet connection."
        else -> fsError.localizedMessage ?: fallback
    }
}
