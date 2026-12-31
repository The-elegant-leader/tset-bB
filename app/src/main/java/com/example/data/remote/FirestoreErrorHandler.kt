package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
    exception: Throwable,
    operationType: OperationType,
    path: String,
) {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerArray = JSONArray()
    user?.providerData?.forEach { info ->
        providerArray.put(
            JSONObject().apply {
                put("providerId", info.providerId)
                put("email", info.email ?: "")
            },
        )
    }
    val payload = JSONObject().apply {
        put("error", exception.message ?: exception.javaClass.simpleName)
        put("operationType", operationType.name)
        put("path", path)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: "null")
                put("email", user?.email ?: "")
                put("emailVerified", user?.isEmailVerified ?: false)
                put("providerInfo", providerArray)
            },
        )
    }
    Log.e("FirestoreError", payload.toString())
}
