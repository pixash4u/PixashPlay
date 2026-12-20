package com.example.online

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.data.local.PixashDao
import com.example.util.CrashLogManager
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class OnlineRepository(
    private val context: Context,
    private val dao: PixashDao
) {
    fun isConfigured(): Boolean = OnlineFirebaseHolder.isConfigured(context)

    fun hasGoogleWebClientId(): Boolean = !OnlineFirebaseHolder.getWebClientId(context).isNullOrBlank()

    fun currentUser(): FirebaseUser? = OnlineFirebaseHolder.getAuth(context)?.currentUser

    // --- Instant Room caches (quota-safe) ---
    fun observeCachedPublicFeed(): Flow<List<OnlinePost>> =
        dao.observeOnlinePostsByBucket(OnlineFeedBuckets.PUBLIC, limit = 200)
            .map { rows -> rows.map { it.toOnlinePost() } }

    fun observeCachedMyPosts(): Flow<List<OnlinePost>> =
        dao.observeOnlinePostsByBucket(OnlineFeedBuckets.MINE, limit = 200)
            .map { rows -> rows.map { it.toOnlinePost() } }

    // --- Auth (Credential Manager + Google Sign-In) ---
    suspend fun attemptSilentSignIn(activityContext: Context): FirebaseUser? {
        if (!isConfigured()) return null
        val webClientId = OnlineFirebaseHolder.getWebClientId(context) ?: return null
        val auth = OnlineFirebaseHolder.getAuth(context) ?: return null
        auth.currentUser?.let { return it }
        val activity = activityContext.findActivity() ?: return null
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleId.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                authResult.user?.also { ensureUserProfile(it) }
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        if (!isConfigured()) {
            return Result.failure(IllegalStateException("Firebase is not configured yet."))
        }
        val webClientId = OnlineFirebaseHolder.getWebClientId(context)
            ?: return Result.failure(
                IllegalStateException("Google Sign-In client ID missing. Enable Google Sign-In in Firebase console and re-download app/google-services.json.")
            )
        val auth = OnlineFirebaseHolder.getAuth(context)
            ?: return Result.failure(IllegalStateException("Firebase Auth unavailable."))
        val activity = activityContext.findActivity()
            ?: return Result.failure(IllegalStateException("Activity context required for Google Sign-In."))

        return try {
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return Result.failure(IllegalStateException("Unexpected credential type returned."))
            }
            val googleId = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleId.idToken, null)
            val user = auth.signInWithCredential(firebaseCred).await().user
                ?: return Result.failure(IllegalStateException("Sign-in succeeded without a user account."))
            ensureUserProfile(user)
            Result.success(user)
        } catch (_: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled by user")
            Result.failure(CancellationException("Sign-in cancelled."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            Result.failure(IllegalStateException(e.message ?: "Google Sign-In failed."))
        } catch (e: Exception) {
            logError("auth", "sign_in", e)
            Result.failure(e)
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
            runCatching {
                OnlineFirebaseHolder.getAuth(context)?.signOut()
            }
            withContext(Dispatchers.IO) {
                dao.clearOnlinePostBucket(OnlineFeedBuckets.MINE)
            }
        }
    }

    private suspend fun ensureUserProfile(user: FirebaseUser) {
        val db = OnlineFirebaseHolder.getFirestore(context) ?: return
        try {
            val ref = db.collection(COL_USERS).document(user.uid)
            val snap = ref.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore('@') ?: "Pixash User")
                .take(120)
            if (!snap.exists()) {
                val payload = mapOf(
                    "displayName" to displayName,
                    "role" to "user",
                    "blocked" to false,
                    "postCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else if (snap.getString("displayName").isNullOrBlank()) {
                ref.update("displayName", displayName).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("write", "users/${user.uid}", e)
        }
    }

    suspend fun loadUserProfileAndAdminFlag(user: FirebaseUser): OnlineUserProfile {
        val fallbackEmail = user.email.orEmpty().lowercase()
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return OnlineUserProfile(uid = user.uid, displayName = user.displayName.orEmpty(), email = fallbackEmail)
        var isAdmin = false
        var role = "user"
        var blocked = false
        var postCount = 0
        var displayName = user.displayName.orEmpty()
        try {
            val userSnap = db.collection(COL_USERS).document(user.uid).get().await()
            if (userSnap.exists()) {
                displayName = userSnap.getString("displayName").orEmpty().ifBlank { displayName }
                role = userSnap.getString("role") ?: "user"
                blocked = userSnap.getBoolean("blocked") == true
                postCount = (userSnap.getLong("postCount") ?: 0L).toInt()
                if (role == "admin") isAdmin = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("get", "users/${user.uid}", e)
        }
        try {
            val adminSnap = db.collection(COL_ADMINS).document(DOC_CONFIG).get().await()
            if (adminSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val emails = (adminSnap.get("emails") as? List<*>)
                    ?.mapNotNull { (it as? String)?.lowercase()?.trim() }
                    .orEmpty()
                if (fallbackEmail.isNotBlank() && fallbackEmail in emails) {
                    isAdmin = true
                }
            } else if (fallbackEmail == ONLINE_ADMIN_SEED_EMAIL && user.isEmailVerified) {
                isAdmin = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("get", "admins/config", e)
            if (fallbackEmail == ONLINE_ADMIN_SEED_EMAIL && user.isEmailVerified) {
                isAdmin = true
            }
        }
        return OnlineUserProfile(
            uid = user.uid,
            displayName = displayName,
            email = fallbackEmail,
            role = if (isAdmin) "admin" else role,
            blocked = blocked,
            postCount = postCount
        )
    }

    suspend fun fetchRequireApproval(): Boolean {
        val db = OnlineFirebaseHolder.getFirestore(context) ?: return true
        return try {
            val snap = db.collection(COL_SETTINGS).document(DOC_MODERATION).get().await()
            if (!snap.exists()) true else snap.getBoolean("requireApproval") != false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            true
        }
    }

    // --- Paginated public feed (20/page, cached to Room) ---
    data class PagedPostsResult(
        val posts: List<OnlinePost>,
        val lastSnapshot: DocumentSnapshot?,
        val hasMore: Boolean
    )

    suspend fun fetchPublicFeedPage(
        after: DocumentSnapshot? = null,
        replaceCache: Boolean = after == null
    ): Result<PagedPostsResult> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            var query: Query = db.collection(COL_POSTS)
                .whereEqualTo("visibility", OnlineVisibility.PUBLIC.wireValue)
                .whereEqualTo("status", OnlinePostStatus.APPROVED.wireValue)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(ONLINE_FEED_PAGE_SIZE.toLong())
            if (after != null) {
                query = query.startAfter(after)
            }
            val snap = query.get().await()
            val posts = snap.documents.mapNotNull { docToPost(it) }
            withContext(Dispatchers.IO) {
                val entities = posts.map { it.toCacheEntity(OnlineFeedBuckets.PUBLIC) }
                if (replaceCache) {
                    dao.replaceOnlinePostBucket(OnlineFeedBuckets.PUBLIC, entities)
                } else if (entities.isNotEmpty()) {
                    dao.upsertOnlinePosts(entities)
                }
            }
            Result.success(
                PagedPostsResult(
                    posts = posts,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.documents.size >= ONLINE_FEED_PAGE_SIZE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("list", COL_POSTS, e)
            Result.failure(e)
        }
    }

    suspend fun fetchMyPostsPage(
        uid: String,
        after: DocumentSnapshot? = null,
        replaceCache: Boolean = after == null
    ): Result<PagedPostsResult> {
        if (uid.isBlank()) return Result.failure(IllegalStateException("Please sign in first."))
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            var query: Query = db.collection(COL_POSTS)
                .whereEqualTo("ownerUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(ONLINE_FEED_PAGE_SIZE.toLong())
            if (after != null) {
                query = query.startAfter(after)
            }
            val snap = query.get().await()
            val posts = snap.documents.mapNotNull { docToPost(it) }
            withContext(Dispatchers.IO) {
                val entities = posts.map { it.toCacheEntity(OnlineFeedBuckets.MINE) }
                if (replaceCache) {
                    dao.replaceOnlinePostBucket(OnlineFeedBuckets.MINE, entities)
                } else if (entities.isNotEmpty()) {
                    dao.upsertOnlinePosts(entities)
                }
            }
            Result.success(
                PagedPostsResult(
                    posts = posts,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.documents.size >= ONLINE_FEED_PAGE_SIZE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("list", "posts(mine)", e)
            Result.failure(e)
        }
    }

    // Active-screen-only snapshot listener for top 20 public posts (detached when user leaves screen)
    fun observeLivePublicTop20(): Flow<List<OnlinePost>> = callbackFlow {
        val db = OnlineFirebaseHolder.getFirestore(context)
        if (db == null) {
            close()
            return@callbackFlow
        }
        val registration = db.collection(COL_POSTS)
            .whereEqualTo("visibility", OnlineVisibility.PUBLIC.wireValue)
            .whereEqualTo("status", OnlinePostStatus.APPROVED.wireValue)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(ONLINE_FEED_PAGE_SIZE.toLong())
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    logError("listen", COL_POSTS, error)
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val posts = snapshot.documents.mapNotNull { docToPost(it) }
                    trySend(posts)
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun cachePublicPosts(posts: List<OnlinePost>) {
        withContext(Dispatchers.IO) {
            dao.upsertOnlinePosts(posts.map { it.toCacheEntity(OnlineFeedBuckets.PUBLIC) })
        }
    }

    // --- Create / Update / Delete posts ---
    suspend fun savePost(draft: OnlinePostDraft, requireApproval: Boolean): Result<String> {
        val user = currentUser() ?: return Result.failure(IllegalStateException("Sign in with Google to share a link."))
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))

        val cleanTitle = draft.title.trim()
        if (cleanTitle.length !in 1..ONLINE_MAX_TITLE_LENGTH) {
            return Result.failure(IllegalArgumentException("Title must be 1 to $ONLINE_MAX_TITLE_LENGTH characters."))
        }
        if (!draft.rightsConfirmed) {
            return Result.failure(IllegalArgumentException("Confirm that you have the rights to share this link."))
        }
        val norm = OnlineLinkUtils.normalizeLink(draft.sourceUrl)
        val normalized = when (norm) {
            is LinkNormalizationResult.Normalized -> norm
            is LinkNormalizationResult.Rejected -> return Result.failure(IllegalArgumentException(norm.reason))
        }
        val thumb = draft.thumbnailB64?.takeIf { it.isNotBlank() }
        if (thumb != null && thumb.length >= ONLINE_MAX_THUMBNAIL_B64_CHARS) {
            return Result.failure(IllegalArgumentException("Thumbnail is too large (max 30 KB JPEG)."))
        }
        val tags = draft.tagsText.split(",")
            .map { it.trim().take(24) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)

        val ownerName = (user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore('@') ?: "Pixash User")
            .take(120)
        val targetStatus = when {
            draft.visibility == OnlineVisibility.PRIVATE -> OnlinePostStatus.APPROVED.wireValue
            !requireApproval -> OnlinePostStatus.APPROVED.wireValue
            else -> OnlinePostStatus.PENDING.wireValue
        }

        return try {
            val isNew = draft.existingPostId.isNullOrBlank()
            val ref = if (isNew) {
                db.collection(COL_POSTS).document()
            } else {
                db.collection(COL_POSTS).document(draft.existingPostId!!)
            }

            if (isNew) {
                val data = mutableMapOf<String, Any>(
                    "ownerUid" to user.uid,
                    "ownerName" to ownerName,
                    "showName" to draft.showName,
                    "type" to draft.type.wireValue,
                    "title" to cleanTitle,
                    "description" to draft.description.trim().take(ONLINE_MAX_DESCRIPTION_LENGTH),
                    "sourceUrl" to normalized.sourceUrl,
                    "playUrl" to normalized.playUrl,
                    "provider" to normalized.provider.wireValue,
                    "visibility" to draft.visibility.wireValue,
                    "status" to targetStatus,
                    "durationMs" to draft.durationMs.coerceAtLeast(0L),
                    "mimeType" to draft.mimeType.ifBlank { normalized.suggestedMimeType.orEmpty() }.take(128),
                    "tags" to tags,
                    "language" to draft.language.trim().take(32),
                    "reportCount" to 0,
                    "rightsConfirmed" to true,
                    "playCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (thumb != null) data["thumbnailB64"] = thumb
                ref.set(data).await()
                runCatching {
                    db.collection(COL_USERS).document(user.uid)
                        .update("postCount", FieldValue.increment(1L)).await()
                }
            } else {
                val existing = ref.get().await()
                val existingStatus = existing.getString("status")
                val existingPlayUrl = existing.getString("playUrl")
                val existingSourceUrl = existing.getString("sourceUrl")
                val keepApproved = existingStatus == OnlinePostStatus.APPROVED.wireValue &&
                    draft.visibility == OnlineVisibility.PUBLIC &&
                    existingPlayUrl == normalized.playUrl &&
                    existingSourceUrl == normalized.sourceUrl
                val nextStatus = if (keepApproved) OnlinePostStatus.APPROVED.wireValue else targetStatus

                val updates = mutableMapOf<String, Any?>(
                    "ownerName" to ownerName,
                    "showName" to draft.showName,
                    "type" to draft.type.wireValue,
                    "title" to cleanTitle,
                    "description" to draft.description.trim().take(ONLINE_MAX_DESCRIPTION_LENGTH),
                    "sourceUrl" to normalized.sourceUrl,
                    "playUrl" to normalized.playUrl,
                    "provider" to normalized.provider.wireValue,
                    "visibility" to draft.visibility.wireValue,
                    "status" to nextStatus,
                    "durationMs" to draft.durationMs.coerceAtLeast(0L),
                    "mimeType" to draft.mimeType.ifBlank { normalized.suggestedMimeType.orEmpty() }.take(128),
                    "tags" to tags,
                    "language" to draft.language.trim().take(32),
                    "rightsConfirmed" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "thumbnailB64" to thumb
                ).filterValues { it != null }
                ref.set(updates, SetOptions.merge()).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("write", COL_POSTS, e)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            db.collection(COL_POSTS).document(postId).delete().await()
            withContext(Dispatchers.IO) { dao.deleteOnlinePostById(postId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("delete", "$COL_POSTS/$postId", e)
            Result.failure(e)
        }
    }

    // --- Reports (one per post per user via deterministic doc ID) ---
    suspend fun submitReport(
        postId: String,
        reason: OnlineReportReason,
        note: String
    ): Result<Unit> {
        val user = currentUser() ?: return Result.failure(IllegalStateException("Sign in with Google to report a post."))
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        val reportId = "${postId}_${user.uid}"
        return try {
            val payload = mapOf(
                "postId" to postId,
                "reporterUid" to user.uid,
                "reason" to reason.wireValue,
                "note" to note.trim().take(500),
                "handled" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection(COL_REPORTS).document(reportId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.failure(IllegalStateException("You have already reported this post."))
            } else {
                logError("create", "$COL_REPORTS/$reportId", e)
                Result.failure(e)
            }
        } catch (e: Exception) {
            logError("create", "$COL_REPORTS/$reportId", e)
            Result.failure(e)
        }
    }

    // --- Admin moderation ---
    suspend fun seedAdminAndModerationConfig(): Result<Unit> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            val adminRef = db.collection(COL_ADMINS).document(DOC_CONFIG)
            if (!adminRef.get().await().exists()) {
                adminRef.set(mapOf("emails" to listOf(ONLINE_ADMIN_SEED_EMAIL))).await()
            }
            val modRef = db.collection(COL_SETTINGS).document(DOC_MODERATION)
            if (!modRef.get().await().exists()) {
                modRef.set(mapOf("requireApproval" to true)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("write", "admins/config", e)
            Result.failure(e)
        }
    }

    suspend fun setRequireApproval(enabled: Boolean): Result<Unit> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            db.collection(COL_SETTINGS).document(DOC_MODERATION)
                .set(mapOf("requireApproval" to enabled), SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("write", "settings/moderation", e)
            Result.failure(e)
        }
    }

    suspend fun fetchPendingPosts(): Result<List<OnlinePost>> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            val snap = db.collection(COL_POSTS)
                .whereEqualTo("status", OnlinePostStatus.PENDING.wireValue)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(ONLINE_FEED_PAGE_SIZE.toLong())
                .get().await()
            Result.success(snap.documents.mapNotNull { docToPost(it) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("list", "posts(pending)", e)
            Result.failure(e)
        }
    }

    suspend fun moderatePost(postId: String, newStatus: OnlinePostStatus): Result<Unit> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            db.collection(COL_POSTS).document(postId)
                .update(
                    mapOf(
                        "status" to newStatus.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("update", "$COL_POSTS/$postId", e)
            Result.failure(e)
        }
    }

    suspend fun fetchUnhandledReports(): Result<List<OnlineReport>> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            val snap = db.collection(COL_REPORTS)
                .whereEqualTo("handled", false)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(ONLINE_FEED_PAGE_SIZE.toLong())
                .get().await()
            val reports = snap.documents.mapNotNull { doc ->
                runCatching { doc.toObject(OnlineReportDto::class.java)?.toDomain(doc.id) }.getOrNull()
            }
            Result.success(reports)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("list", "reports(unhandled)", e)
            Result.failure(e)
        }
    }

    suspend fun markReportHandled(reportId: String, removePostId: String? = null): Result<Unit> {
        val db = OnlineFirebaseHolder.getFirestore(context)
            ?: return Result.failure(IllegalStateException("Firebase is not configured yet."))
        return try {
            db.collection(COL_REPORTS).document(reportId)
                .update("handled", true).await()
            if (!removePostId.isNullOrBlank()) {
                moderatePost(removePostId, OnlinePostStatus.REMOVED)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logError("update", "$COL_REPORTS/$reportId", e)
            Result.failure(e)
        }
    }

    private fun docToPost(doc: DocumentSnapshot): OnlinePost? =
        runCatching {
            val dto = doc.toObject(OnlinePostDto::class.java) ?: return@runCatching null
            dto.toDomain(doc.id)
        }.getOrNull()

    private fun logError(operation: String, path: String, error: Exception) {
        val code = (error as? FirebaseFirestoreException)?.code?.name ?: error.javaClass.simpleName
        val summary = "OnlineFirestore op=$operation path=$path code=$code"
        Log.e(TAG, summary)
        runCatching { CrashLogManager.logEvent(context, "Online", summary) }
    }

    companion object {
        private const val TAG = "PixashOnline"
        const val COL_POSTS = "posts"
        const val COL_REPORTS = "reports"
        const val COL_USERS = "users"
        const val COL_ADMINS = "admins"
        const val COL_SETTINGS = "settings"
        const val DOC_CONFIG = "config"
        const val DOC_MODERATION = "moderation"
    }
}
