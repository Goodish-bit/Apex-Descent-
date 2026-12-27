package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.domain.BikeUpgrades
import com.example.domain.CareerState
import com.example.domain.PersonalBestRecord
import com.example.domain.RiderGear
import com.example.domain.SteerAssist
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try { FirebaseAuth.getInstance().currentUser } catch (_: Exception) { null }
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudCareerProfile(
    val userId: String = "",
    val callsign: String = "APEX RIDER",
    val credits: Long = 600L,
    val xp: Long = 0L,
    val unlockedCourseIds: List<String> = listOf("vesper_pass", "porto_sol"),
    val framePaintId: String = "gloss_red",
    val helmetColorId: String = "ink_black",
    val gogglesColorId: String = "amber_iridium",
    val jerseyColorId: String = "vermilion",
    val glovesColorId: String = "cream_tan",
    val frameLevel: Long = 1L,
    val forkLevel: Long = 1L,
    val shockLevel: Long = 1L,
    val wheelsLevel: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPersonalBest(
    val userId: String = "",
    val courseId: String = "",
    val assistLevel: String = "MANUAL",
    val bestTimeMs: Long = 0L,
    val topSpeedKmh: Double = 0.0,
    val longestAirMs: Long = 0L,
    val recoveries: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Optional Google Sign-In + Firestore cloud save synchronization manager.
 * Always operates strictly under the named Firestore database ID.
 */
class FirestoreSyncManager(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore? = try {
        val dbId = appContext.getString(R.string.firestore_database_id)
        if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else null
    } catch (e: Exception) {
        Log.w("FirestoreSync", "Firestore unavailable: ${e.message}")
        null
    }

    private val auth: FirebaseAuth? = try {
        Firebase.auth
    } catch (e: Exception) {
        null
    }

    val currentUser get() = auth?.currentUser

    private fun requireUserId(): String =
        auth?.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required for cloud sync.")

    fun addAuthListener(listener: FirebaseAuth.AuthStateListener) {
        auth?.addAuthStateListener(listener)
    }

    fun removeAuthListener(listener: FirebaseAuth.AuthStateListener) {
        auth?.removeAuthStateListener(listener)
    }

    @Suppress("DiscouragedApi")
    private fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        return try {
            context.getString(resId).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun attemptAutoSignIn(
        activityContext: Context,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        if (auth?.currentUser != null) {
            onSuccess(); return
        }
        val activity = activityContext.findActivity() ?: run { onUnauthenticated(); return }
        val clientId = resolveWebClientId(activityContext) ?: run {
            onUnauthenticated()
            return
        }
        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onSuccess()
                } else onUnauthenticated()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun signInWithGoogle(
        activityContext: Context,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit
    ) {
        val activity = activityContext.findActivity() ?: run {
            onError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        val clientId = resolveWebClientId(activityContext) ?: run {
            onError("Cloud save is unavailable in this build (missing Firebase config). Progress stays saved offline.")
            return
        }
        val credentialManager = CredentialManager.create(activityContext)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onSuccess()
                } else {
                    onError("Unexpected credential type returned.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onError(e.localizedMessage ?: "Google Sign-In failed.")
            }
        }
    }

    fun signOut(activityContext: Context, scope: CoroutineScope, onComplete: () -> Unit) {
        val credentialManager = CredentialManager.create(activityContext)
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    try { Firebase.auth.signOut() } catch (_: Exception) { }
                    onComplete()
                }
            }
        }
    }

    /**
     * Merges local offline CareerState with cloud Firestore data safely:
     * - Unlocks: union of local & cloud
     * - Upgrades / XP / Credits: highest value preserved
     * - Personal Bests: fastest elapsed time kept per (courseId, assistLevel)
     */
    suspend fun syncAndMerge(local: CareerState): Result<CareerState> {
        val firestore = db ?: return Result.failure(IllegalStateException("Cloud database unavailable."))
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val profilePath = "users/$uid"
        val pbColPath = "users/$uid/personalBests"

        return try {
            val profileRef = firestore.collection("users").document(uid)
            val remoteSnap = profileRef.get().await()
            val remoteProfile = if (remoteSnap.exists()) {
                remoteSnap.toObject(CloudCareerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            val remotePbSnap = profileRef.collection("personalBests").get().await()
            val remoteBests = remotePbSnap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                val courseId = data["courseId"] as? String ?: return@mapNotNull null
                val assistRaw = data["assistLevel"] as? String ?: "MANUAL"
                val assist = SteerAssist.entries.firstOrNull { it.name == assistRaw } ?: SteerAssist.MANUAL
                val bestTimeMs = (data["bestTimeMs"] as? Number)?.toLong() ?: return@mapNotNull null
                if (bestTimeMs <= 0L) return@mapNotNull null
                PersonalBestRecord(
                    courseId = courseId,
                    assistLevel = assist,
                    bestTimeMs = bestTimeMs,
                    topSpeedKmh = (data["topSpeedKmh"] as? Number)?.toFloat() ?: 0f,
                    longestAirMs = (data["longestAirMs"] as? Number)?.toLong() ?: 0L,
                    recoveries = (data["recoveries"] as? Number)?.toInt() ?: 0,
                    recordedAtEpochMs = System.currentTimeMillis()
                )
            }.associateBy { "${it.courseId}_${it.assistLevel.name}" }

            // Merge profile
            val mergedUnlocked = (local.unlockedCourseIds + (remoteProfile?.unlockedCourseIds ?: emptyList()))
                .filter { it.isNotBlank() }
                .distinct()
                .take(15)
                .toSet()
                .ifEmpty { setOf("vesper_pass", "porto_sol") }

            val mergedUpgrades = BikeUpgrades(
                frameLevel = maxOf(local.upgrades.frameLevel, (remoteProfile?.frameLevel ?: 1L).toInt()).coerceIn(1, 5),
                forkLevel = maxOf(local.upgrades.forkLevel, (remoteProfile?.forkLevel ?: 1L).toInt()).coerceIn(1, 5),
                shockLevel = maxOf(local.upgrades.shockLevel, (remoteProfile?.shockLevel ?: 1L).toInt()).coerceIn(1, 5),
                wheelsLevel = maxOf(local.upgrades.wheelsLevel, (remoteProfile?.wheelsLevel ?: 1L).toInt()).coerceIn(1, 5)
            )

            val safeCallsign = local.riderGear.callsign.trim().ifEmpty { "APEX RIDER" }.take(24)
            val mergedCredits = maxOf(local.credits, (remoteProfile?.credits ?: 0L).toInt()).coerceIn(0, 100_000_000)
            val mergedXp = maxOf(local.xp, (remoteProfile?.xp ?: 0L).toInt()).coerceIn(0, 100_000_000)

            val profilePayload = mutableMapOf<String, Any>(
                "callsign" to safeCallsign,
                "credits" to mergedCredits,
                "xp" to mergedXp,
                "unlockedCourseIds" to mergedUnlocked.toList(),
                "framePaintId" to local.framePaintId.take(32),
                "helmetColorId" to local.riderGear.helmetColorId.take(32),
                "gogglesColorId" to local.riderGear.gogglesColorId.take(32),
                "jerseyColorId" to local.riderGear.jerseyColorId.take(32),
                "glovesColorId" to local.riderGear.glovesColorId.take(32),
                "frameLevel" to mergedUpgrades.frameLevel,
                "forkLevel" to mergedUpgrades.forkLevel,
                "shockLevel" to mergedUpgrades.shockLevel,
                "wheelsLevel" to mergedUpgrades.wheelsLevel,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (remoteSnap.exists()) {
                profileRef.update(profilePayload).await()
            } else {
                profilePayload["userId"] = uid
                profilePayload["createdAt"] = FieldValue.serverTimestamp()
                profileRef.set(profilePayload).await()
            }

            // Merge personal bests (fastest wins!)
            val allKeys = local.personalBests.keys + remoteBests.keys
            val mergedBests = mutableMapOf<String, PersonalBestRecord>()
            for (k in allKeys) {
                val l = local.personalBests[k]
                val r = remoteBests[k]
                val winner = when {
                    l == null -> r!!
                    r == null -> l
                    l.bestTimeMs <= r.bestTimeMs -> l
                    else -> r
                }
                mergedBests[k] = winner

                // Upload to Firestore if local was newer/faster or absent remotely
                if (r == null || (l != null && l.bestTimeMs < r.bestTimeMs)) {
                    val docId = "${winner.courseId}_${winner.assistLevel.name}"
                    val pbRef = profileRef.collection("personalBests").document(docId)
                    val pbFields = mutableMapOf<String, Any>(
                        "bestTimeMs" to winner.bestTimeMs.coerceIn(1L, 3_600_000L),
                        "topSpeedKmh" to winner.topSpeedKmh.toDouble().coerceIn(0.0, 250.0),
                        "longestAirMs" to winner.longestAirMs.coerceIn(0L, 60_000L),
                        "recoveries" to winner.recoveries.coerceIn(0, 999),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (r == null) {
                        pbFields["userId"] = uid
                        pbFields["courseId"] = winner.courseId
                        pbFields["assistLevel"] = winner.assistLevel.name
                        pbFields["createdAt"] = FieldValue.serverTimestamp()
                        pbRef.set(pbFields).await()
                    } else {
                        pbRef.update(pbFields).await()
                    }
                }
            }

            Result.success(
                local.copy(
                    credits = mergedCredits,
                    xp = mergedXp,
                    unlockedCourseIds = mergedUnlocked,
                    upgrades = mergedUpgrades,
                    riderGear = RiderGear(
                        callsign = safeCallsign,
                        helmetColorId = local.riderGear.helmetColorId,
                        gogglesColorId = local.riderGear.gogglesColorId,
                        jerseyColorId = local.riderGear.jerseyColorId,
                        glovesColorId = local.riderGear.glovesColorId
                    ),
                    personalBests = mergedBests,
                    lastSyncedEpochMs = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$profilePath / $pbColPath")
            Result.failure(e)
        }
    }
}
