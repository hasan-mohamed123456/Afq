package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CallRecord
import com.example.data.model.CallSignal
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.Contact
import com.example.data.model.PublicHandle
import com.example.data.model.SocialComment
import com.example.data.model.SocialFollow
import com.example.data.model.SocialGroup
import com.example.data.model.SocialPost
import com.example.data.model.SocialStory
import com.example.data.model.StatusUpdate
import com.example.data.model.UserProfile
import com.example.data.preferences.ThemePreferences
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class WatsChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val themePreferences: ThemePreferences? = null
) : ChatDataSource {
    override val isCloudBacked: Boolean = true
    private val observedMessageCounts = ConcurrentHashMap<String, Int>()

    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        themePreferences = ThemePreferences(context.applicationContext)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول قبل الوصول إلى البيانات السحابية.")
    }

    private fun <T> wrapFlow(
        path: String,
        uid: String,
        upstream: Flow<T>
    ): Flow<T> = upstream.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- REALTIME STREAMS ---

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("users").document(uid)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            snapshot.toObject(
                                UserProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
            )
        )
    }

    override fun observeContacts(userId: String): Flow<List<Contact>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "users/$uid/contacts"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("users").document(uid).collection("contacts")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            Contact::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedBy { it.displayName.lowercase() }
                    }
            )
        )
    }

    override fun observeChats(userId: String): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "chats"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("chats")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            ChatThread::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedWith(
                            compareByDescending<ChatThread> { uid in it.pinnedBy }
                                .thenByDescending { it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                    }
            )
        )
    }

    override fun observeChat(userId: String, chatId: String): Flow<ChatThread?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        require(chatId.isNotBlank()) { "Chat ID required" }
        val path = "chats/$chatId"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("chats").document(chatId)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            snapshot.toObject(
                                ChatThread::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
            )
        )
    }

    override fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        require(chatId.isNotBlank()) { "Chat ID required" }
        val path = "chats/$chatId/messages"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("chats").document(chatId).collection("messages")
                    .whereArrayContains("memberUids", uid)
                    .snapshots(MetadataChanges.INCLUDE)
                    .map { snapshot ->
                        observedMessageCounts[chatId] = snapshot.size()
                        val nowMs = System.currentTimeMillis()
                        val ordered = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(
                                ChatMessage::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.copy(isPendingWrite = doc.metadata.hasPendingWrites())
                        }
                            .filter { it.expiresAtMillis == null || it.expiresAtMillis > nowMs }
                            .sortedWith(
                                compareBy<ChatMessage> {
                                    it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000L, 0)
                                }.thenBy { it.id }
                            )
                        retainLatestMessages(ordered, MAX_MESSAGES_PER_CHAT)
                    }
            )
        )
    }

    override fun observeStatuses(userId: String): Flow<List<StatusUpdate>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "statuses"
        val cutoffMillis = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("statuses")
                    .whereArrayContains("viewerUids", uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            StatusUpdate::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                            .filter { status ->
                                val ts = status.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                ts >= cutoffMillis
                            }
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    override fun observeCalls(userId: String): Flow<List<CallRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch" }
        val path = "calls"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("calls")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            CallRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    // --- ACCOUNT & PROFILE ---

    override suspend fun ensureUserInitialized(): Result<UserProfile> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val currentUser = auth.currentUser ?: error("المستخدم غير مسجل الدخول")
            val (pendingName, pendingPhone, pendingPhoto) = themePreferences?.consumePendingRegistration()
                ?: Triple(null, null, null)
            val phone = (currentUser.phoneNumber ?: pendingPhone)?.take(30)?.takeIf { it.isNotBlank() }

            val userRef = db.collection("users").document(currentUser.uid)
            val existing = userRef.get().await()
            if (existing.exists()) {
                val profile = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(uid = currentUser.uid)
                val resolvedPhone = phone ?: profile.phoneNumber
                val resolvedPhoto = pendingPhoto?.takeIf { it.length <= 65_000 } ?: profile.photoBase64
                val resolvedName = pendingName?.take(80)?.takeIf { it.isNotBlank() && (profile.displayName == "مستخدم واتس شات" || profile.displayName == "مستخدم واتس غرام" || profile.displayName == "مستخدم مدار") }
                    ?: profile.displayName
                val updates = mutableMapOf<String, Any>(
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!resolvedPhone.isNullOrBlank() && resolvedPhone != profile.phoneNumber) {
                    updates["phoneNumber"] = resolvedPhone
                }
                if (!resolvedPhoto.isNullOrBlank() && resolvedPhoto != profile.photoBase64) {
                    updates["photoBase64"] = resolvedPhoto
                }
                if (resolvedName != profile.displayName) {
                    updates["displayName"] = resolvedName
                }
                userRef.update(updates).await()
                if (profile.handle.isNotBlank()) {
                    val handleRef = db.collection("handles").document(profile.handle)
                    val handleSnap = handleRef.get().await()
                    if (handleSnap.exists()) {
                        val handleUpdates = mutableMapOf<String, Any>(
                            "online" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (!resolvedPhoto.isNullOrBlank() && resolvedPhoto != profile.photoBase64) {
                            handleUpdates["photoBase64"] = resolvedPhoto
                        }
                        if (resolvedName != profile.displayName) {
                            handleUpdates["displayName"] = resolvedName
                        }
                        handleRef.update(handleUpdates).await()
                    }
                }
                val resolvedProfile = profile.copy(
                    displayName = resolvedName,
                    phoneNumber = resolvedPhone,
                    photoBase64 = resolvedPhoto,
                    online = true
                )
                try {
                    getOrCreateSelfChat(resolvedProfile)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best-effort starter chat; never block sign-in
                }
                Result.success(resolvedProfile)
            } else {
                val rawName = pendingName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
                    ?: currentUser.displayName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
                    ?: currentUser.email?.substringBefore("@")?.take(80)?.takeIf { it.isNotEmpty() }
                    ?: phone?.take(30)?.takeIf { it.isNotEmpty() }
                    ?: "مستخدم أفق"
                val baseHandle = sanitizeHandle(
                    currentUser.email?.substringBefore("@")
                        ?: currentUser.displayName
                        ?: pendingName
                        ?: phone?.let { "p_${it.filter { c -> c.isDigit() }.takeLast(6)}" }
                        ?: "user"
                )
                val suffix = currentUser.uid.lowercase().replace(Regex("[^a-z0-9]"), "").take(4)
                    .ifEmpty { "01" }
                var candidateHandle = "${baseHandle.take(20)}_$suffix"
                if (candidateHandle.length < 3) candidateHandle = "user_$suffix"
                val handleCheck = db.collection("handles").document(candidateHandle).get().await()
                if (handleCheck.exists() && handleCheck.getString("uid") != currentUser.uid) {
                    candidateHandle = "u_${currentUser.uid.lowercase().replace(Regex("[^a-z0-9]"), "").take(16)}"
                }
                val photoUrl = currentUser.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }
                val photoBase64 = pendingPhoto?.takeIf { it.length <= 65_000 }
                val email = currentUser.email?.take(150)?.takeIf { it.isNotBlank() }
                val defaultAbout = "مرحباً! أستخدم أفق"

                val userPayload = mutableMapOf<String, Any?>(
                    "uid" to currentUser.uid,
                    "displayName" to rawName,
                    "email" to email,
                    "phoneNumber" to phone,
                    "handle" to candidateHandle,
                    "about" to defaultAbout,
                    "photoUrl" to photoUrl,
                    "photoBase64" to photoBase64,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                val handlePayload = mutableMapOf<String, Any?>(
                    "uid" to currentUser.uid,
                    "handle" to candidateHandle,
                    "displayName" to rawName,
                    "about" to defaultAbout,
                    "photoUrl" to photoUrl,
                    "photoBase64" to photoBase64,
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                val batch = db.batch()
                batch.set(userRef, userPayload)
                batch.set(db.collection("handles").document(candidateHandle), handlePayload)
                batch.commit().await()

                val newProfile = UserProfile(
                    id = currentUser.uid,
                    uid = currentUser.uid,
                    displayName = rawName,
                    email = email,
                    phoneNumber = phone,
                    handle = candidateHandle,
                    about = defaultAbout,
                    photoUrl = photoUrl,
                    photoBase64 = photoBase64,
                    online = true
                )
                try {
                    getOrCreateSelfChat(newProfile)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best-effort starter chat; never block sign-in
                }
                Result.success(newProfile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid"
        return try {
            val userSnap = db.collection("users").document(uid).get().await()
            if (userSnap.exists()) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "online" to online,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val handle = userSnap.getString("handle").orEmpty()
                if (handle.isNotBlank()) {
                    val handleRef = db.collection("handles").document(handle)
                    if (handleRef.get().await().exists()) {
                        handleRef.update(
                            mapOf(
                                "online" to online,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(
        currentProfile: UserProfile,
        displayName: String,
        about: String,
        requestedHandle: String,
        photoBase64: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "الاسم لا يمكن أن يكون فارغاً" }
            val cleanAbout = about.trim().take(160)
            val cleanHandle = requestedHandle.trim().lowercase().removePrefix("@")
            require(HANDLE_REGEX.matches(cleanHandle)) {
                "المعرّف يجب أن يكون من 3 إلى 30 حرفاً إنجليزياً صغيراً أو أرقام أو _"
            }
            val normalizedPhoto = photoBase64?.takeIf { it.isNotBlank() } ?: ""
            require(normalizedPhoto.length <= 65_000) { "حجم الصورة كبير جداً" }

            val userRef = db.collection("users").document(activeUid)
            val oldHandle = currentProfile.handle
            if (cleanHandle != oldHandle) {
                val targetHandleRef = db.collection("handles").document(cleanHandle)
                val targetSnap = targetHandleRef.get().await()
                if (targetSnap.exists() && targetSnap.getString("uid") != activeUid) {
                    return Result.failure(IllegalStateException("هذا المعرّف مستخدم بالفعل، اختر معرّفاً آخر"))
                }
                val newHandlePayload = mutableMapOf<String, Any?>(
                    "uid" to activeUid,
                    "handle" to cleanHandle,
                    "displayName" to cleanName,
                    "about" to cleanAbout,
                    "photoUrl" to currentProfile.photoUrl?.take(500)?.takeIf { it.isNotBlank() },
                    "photoBase64" to normalizedPhoto.takeIf { it.isNotBlank() },
                    "online" to currentProfile.online,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                val batch = db.batch()
                batch.set(targetHandleRef, newHandlePayload)
                if (oldHandle.isNotBlank()) {
                    batch.delete(db.collection("handles").document(oldHandle))
                }
                batch.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "about" to cleanAbout,
                        "handle" to cleanHandle,
                        "photoBase64" to normalizedPhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                val batch = db.batch()
                batch.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "about" to cleanAbout,
                        "photoBase64" to normalizedPhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (oldHandle.isNotBlank()) {
                    batch.update(
                        db.collection("handles").document(oldHandle),
                        mapOf(
                            "displayName" to cleanName,
                            "about" to cleanAbout,
                            "photoBase64" to normalizedPhoto,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CONTACTS ---

    override suspend fun addContactByHandle(rawHandle: String): Result<Contact> {
        val uid = auth.currentUser?.uid
        val normalized = rawHandle.trim().lowercase().removePrefix("@")
        val path = "handles/$normalized"
        return try {
            val activeUid = requireUserId()
            require(HANDLE_REGEX.matches(normalized)) {
                "أدخل معرّفاً صحيحاً (3 إلى 30 حرفاً إنجليزياً أو رقماً أو _)"
            }
            val snap = db.collection("handles").document(normalized).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على مستخدم بالمعرّف @$normalized"))
            }
            val publicHandle = snap.toObject(
                PublicHandle::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات المستخدم"))

            if (publicHandle.uid == activeUid) {
                return Result.failure(IllegalArgumentException("هذا معرّفك الشخصي! استخدم 'راسل نفسك' لفتح ملاحظاتك."))
            }

            val contactRef = db.collection("users").document(activeUid)
                .collection("contacts").document(publicHandle.uid)
            val existingContact = contactRef.get().await()
            val safePhotoBase64 = publicHandle.photoBase64?.takeIf { it.isNotBlank() && it.length <= 65_000 }
            if (existingContact.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "handle" to publicHandle.handle,
                    "displayName" to publicHandle.displayName,
                    "about" to publicHandle.about,
                    "photoUrl" to publicHandle.photoUrl?.take(500)?.takeIf { it.isNotBlank() },
                    "photoBase64" to safePhotoBase64,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                contactRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "contactUid" to publicHandle.uid,
                    "handle" to publicHandle.handle,
                    "displayName" to publicHandle.displayName,
                    "about" to publicHandle.about,
                    "photoUrl" to publicHandle.photoUrl?.take(500)?.takeIf { it.isNotBlank() },
                    "photoBase64" to safePhotoBase64,
                    "blocked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                contactRef.set(payload).await()
            }

            Result.success(
                Contact(
                    id = publicHandle.uid,
                    contactUid = publicHandle.uid,
                    handle = publicHandle.handle,
                    displayName = publicHandle.displayName,
                    about = publicHandle.about,
                    photoUrl = publicHandle.photoUrl,
                    photoBase64 = safePhotoBase64,
                    blocked = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleBlockContact(contactId: String, blocked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/contacts/$contactId"
        return try {
            val activeUid = requireUserId()
            require(contactId.isNotBlank()) { "Contact ID required" }
            db.collection("users").document(activeUid)
                .collection("contacts").document(contactId)
                .update(
                    mapOf(
                        "blocked" to blocked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteContact(contactId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/contacts/$contactId"
        return try {
            val activeUid = requireUserId()
            require(contactId.isNotBlank()) { "Contact ID required" }
            db.collection("users").document(activeUid)
                .collection("contacts").document(contactId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CHATS ---

    override suspend fun getOrCreateSelfChat(userProfile: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid
        val chatId = "self_${uid ?: "unauthenticated"}"
        val path = "chats/$chatId"
        return try {
            val activeUid = requireUserId()
            val validChatId = "self_$activeUid"
            val chatRef = db.collection("chats").document(validChatId)
            val snap = chatRef.get().await()
            if (!snap.exists()) {
                val memberPhotos = userProfile.photoUrl?.takeIf { it.isNotBlank() }
                    ?.let { mapOf(activeUid to it) } ?: emptyMap()
                val payload = mapOf(
                    "chatType" to "self",
                    "title" to "ملاحظاتي الشخصية",
                    "memberUids" to listOf(activeUid),
                    "memberNames" to mapOf(activeUid to userProfile.displayName.ifBlank { "أنا" }),
                    "memberPhotos" to memberPhotos,
                    "createdBy" to activeUid,
                    "lastMessageText" to "مساحتك الخاصة لحفظ الملاحظات والصور والروابط",
                    "lastMessageSenderId" to activeUid,
                    "lastMessageType" to "system",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to mapOf(activeUid to 0L),
                    "pinnedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "archivedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(payload).await()
            }
            Result.success(validChatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun getOrCreateDirectChat(
        userProfile: UserProfile,
        contact: Contact
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val sorted = listOf(uid, contact.contactUid).sorted()
        val chatId = "dm_${sorted[0]}_${sorted[1]}"
        val path = "chats/$chatId"
        return try {
            val activeUid = requireUserId()
            val pair = listOf(activeUid, contact.contactUid).sorted()
            val deterministicId = "dm_${pair[0]}_${pair[1]}"
            val chatRef = db.collection("chats").document(deterministicId)
            val snap = chatRef.get().await()
            if (!snap.exists()) {
                val photos = buildMap {
                    userProfile.photoUrl?.takeIf { it.isNotBlank() }?.let { put(activeUid, it) }
                    contact.photoUrl?.takeIf { it.isNotBlank() }?.let { put(contact.contactUid, it) }
                }
                val payload = mapOf(
                    "chatType" to "direct",
                    "title" to "",
                    "memberUids" to listOf(activeUid, contact.contactUid),
                    "memberNames" to mapOf(
                        activeUid to userProfile.displayName.ifBlank { "أنا" },
                        contact.contactUid to contact.displayName
                    ),
                    "memberPhotos" to photos,
                    "createdBy" to activeUid,
                    "lastMessageText" to "بدأت المحادثة",
                    "lastMessageSenderId" to activeUid,
                    "lastMessageType" to "system",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to mapOf(activeUid to 0L, contact.contactUid to 0L),
                    "pinnedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "archivedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(payload).await()
            }
            Result.success(deterministicId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun createSecretChat(
        userProfile: UserProfile,
        contact: Contact,
        disappearingSeconds: Long
    ): Result<String> {
        val path = "chats"
        return try {
            val activeUid = requireUserId()
            val safeTimer = disappearingSeconds.coerceIn(10L, 604800L)
            val docRef = db.collection("chats").document()
            val photos = buildMap {
                userProfile.photoUrl?.takeIf { it.isNotBlank() }?.let { put(activeUid, it) }
                contact.photoUrl?.takeIf { it.isNotBlank() }?.let { put(contact.contactUid, it) }
            }
            val payload = mapOf(
                "chatType" to "secret",
                "title" to contact.displayName.trim().take(80),
                "description" to "محادثة سرية ذاتية الاختفاء",
                "memberUids" to listOf(activeUid, contact.contactUid),
                "memberNames" to mapOf(
                    activeUid to userProfile.displayName.ifBlank { "أنا" },
                    contact.contactUid to contact.displayName
                ),
                "memberPhotos" to photos,
                "createdBy" to activeUid,
                "lastMessageText" to "🔒 بدأت المحادثة السرية (اختفاء تلقائي)",
                "lastMessageSenderId" to activeUid,
                "lastMessageType" to "system",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to mapOf(activeUid to 0L, contact.contactUid to 0L),
                "pinnedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "archivedBy" to emptyList<String>(),
                "disappearingSeconds" to safeTimer,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun createGroupChat(
        userProfile: UserProfile,
        title: String,
        selectedContacts: List<Contact>,
        description: String
    ): Result<String> {
        val path = "chats"
        return try {
            val activeUid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "أدخل اسم المجموعة" }

            val memberUids = (listOf(activeUid) + selectedContacts.map { it.contactUid })
                .distinct()
                .take(25)
            val memberNames = buildMap {
                put(activeUid, userProfile.displayName.ifBlank { "أنا" })
                selectedContacts.forEach { put(it.contactUid, it.displayName) }
            }
            val memberPhotos = buildMap {
                userProfile.photoUrl?.takeIf { it.isNotBlank() }?.let { put(activeUid, it) }
                selectedContacts.forEach { c ->
                    c.photoUrl?.takeIf { it.isNotBlank() }?.let { put(c.contactUid, it) }
                }
            }
            val unreadCounts = memberUids.associateWith { 0L }
            val docRef = db.collection("chats").document()
            val payload = mapOf(
                "chatType" to "group",
                "title" to cleanTitle,
                "description" to description.trim().take(300),
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "memberPhotos" to memberPhotos,
                "createdBy" to activeUid,
                "lastMessageText" to "أنشأ ${userProfile.displayName} المجموعة",
                "lastMessageSenderId" to activeUid,
                "lastMessageType" to "system",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unreadCounts,
                "pinnedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "archivedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun createChannelChat(
        userProfile: UserProfile,
        title: String,
        description: String,
        subscribers: List<Contact>
    ): Result<String> {
        val path = "chats"
        return try {
            val activeUid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "أدخل اسم القناة" }

            val memberUids = (listOf(activeUid) + subscribers.map { it.contactUid })
                .distinct()
                .take(25)
            val memberNames = buildMap {
                put(activeUid, userProfile.displayName.ifBlank { "أنا" })
                subscribers.forEach { put(it.contactUid, it.displayName) }
            }
            val docRef = db.collection("chats").document()
            val payload = mapOf(
                "chatType" to "channel",
                "title" to cleanTitle,
                "description" to description.trim().take(300),
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "memberPhotos" to emptyMap<String, String>(),
                "createdBy" to activeUid,
                "lastMessageText" to "تم إنشاء قناة \"$cleanTitle\"",
                "lastMessageSenderId" to activeUid,
                "lastMessageType" to "system",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to memberUids.associateWith { 0L },
                "pinnedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "archivedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addMembersToChat(chat: ChatThread, newContacts: List<Contact>): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            requireUserId()
            if (newContacts.isEmpty()) return Result.success(Unit)
            val updatedUids = (chat.memberUids + newContacts.map { it.contactUid }).distinct().take(25)
            val updatedNames = chat.memberNames.toMutableMap().apply {
                newContacts.forEach { put(it.contactUid, it.displayName) }
            }
            val updatedPhotos = chat.memberPhotos.toMutableMap().apply {
                newContacts.forEach { c ->
                    c.photoUrl?.takeIf { it.isNotBlank() }?.let { put(c.contactUid, it) }
                }
            }
            val updatedUnread = chat.unreadCounts.toMutableMap().apply {
                newContacts.forEach { putIfAbsent(it.contactUid, 0L) }
            }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberNames" to updatedNames,
                    "memberPhotos" to updatedPhotos,
                    "unreadCounts" to updatedUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateChatMetadata(
        chat: ChatThread,
        title: String,
        description: String,
        disappearingSeconds: Long
    ): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            requireUserId()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "title" to title.trim().take(80),
                    "description" to description.trim().take(300),
                    "disappearingSeconds" to disappearingSeconds.coerceIn(0L, 604800L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun setChatDisappearingTimer(chat: ChatThread, seconds: Long): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            requireUserId()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "disappearingSeconds" to seconds.coerceIn(0L, 604800L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun pinChatMessage(chat: ChatThread, message: ChatMessage?): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            requireUserId()
            val snippet = message?.let {
                when {
                    it.text.isNotBlank() -> it.text.take(180)
                    !it.pollQuestion.isNullOrBlank() -> "📊 ${it.pollQuestion}"
                    !it.audioBase64.isNullOrBlank() -> "🎤 رسالة صوتية"
                    !it.fileName.isNullOrBlank() -> "📎 ${it.fileName}"
                    !it.imageBase64.isNullOrBlank() -> if (it.messageType == "sticker") "✨ ملصق" else "📷 صورة"
                    else -> "رسالة مثبّتة"
                }
            } ?: ""
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "pinnedMessageId" to (message?.id ?: ""),
                    "pinnedMessageText" to snippet.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearChatMessages(chat: ChatThread): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            val msgsSnap = db.collection("chats").document(chat.id)
                .collection("messages")
                .whereEqualTo("senderId", uid)
                .get()
                .await()
            val batch = db.batch()
            msgsSnap.documents.take(400).forEach { doc -> batch.delete(doc.reference) }
            batch.update(
                db.collection("chats").document(chat.id),
                mapOf(
                    "lastMessageText" to "تم مسح سجل الدردشة",
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to "system",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to chat.memberUids.associateWith { 0L },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleChatFlag(
        chat: ChatThread,
        field: String,
        enabled: Boolean
    ): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            require(field in setOf("pinnedBy", "mutedBy", "archivedBy"))
            val currentList = when (field) {
                "pinnedBy" -> chat.pinnedBy
                "mutedBy" -> chat.mutedBy
                else -> chat.archivedBy
            }
            val updated = if (enabled) {
                (currentList + uid).distinct().take(25)
            } else {
                currentList.filter { it != uid }
            }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    field to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markChatRead(
        chat: ChatThread,
        messages: List<ChatMessage>,
        updateReadReceipts: Boolean
    ): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            val needsChatReset = chat.unreadCountFor(uid) > 0
            val unreadMessages = if (updateReadReceipts) {
                messages.filter { it.senderId != uid && uid !in it.readBy }.takeLast(20)
            } else {
                emptyList()
            }
            if (!needsChatReset && unreadMessages.isEmpty()) return Result.success(Unit)

            val batch = db.batch()
            if (needsChatReset) {
                val updatedCounts = chat.unreadCounts.toMutableMap()
                updatedCounts[uid] = 0L
                batch.update(
                    db.collection("chats").document(chat.id),
                    mapOf(
                        "unreadCounts" to updatedCounts,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            unreadMessages.forEach { msg ->
                val newReadBy = (msg.readBy + uid).distinct().take(25)
                batch.update(
                    db.collection("chats").document(chat.id)
                        .collection("messages").document(msg.id),
                    mapOf(
                        "readBy" to newReadBy,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MESSAGES ---

    override suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        imageBase64: String?,
        replyTo: ChatMessage?,
        customMessageId: String?
    ): Result<Unit> = sendRichMessage(
        chat = chat,
        senderName = senderName,
        draft = MessageContentDraft(
            messageType = if (!imageBase64.isNullOrBlank()) "image" else "text",
            text = text,
            imageBase64 = imageBase64
        ),
        replyTo = replyTo,
        customMessageId = customMessageId
    )

    override suspend fun sendRichMessage(
        chat: ChatThread,
        senderName: String,
        draft: MessageContentDraft,
        replyTo: ChatMessage?,
        customMessageId: String?
    ): Result<Unit> {
        val path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = draft.text.trim().take(4000)
            val cleanImage = draft.imageBase64?.takeIf { it.isNotBlank() && it.length <= 120_000 }
            val cleanAudio = draft.audioBase64?.takeIf { it.isNotBlank() && it.length <= 180_000 }
            val cleanFile = draft.fileName?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
            val cleanPollQ = draft.pollQuestion?.trim()?.take(250)?.takeIf { it.isNotEmpty() }
            val cleanPollOpts = draft.pollOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(10)
            val cleanLocLabel = draft.locationLabel?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val cleanContactName = draft.sharedContactName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
            val cleanContactHandle = draft.sharedContactHandle?.trim()?.take(35)?.takeIf { it.isNotEmpty() }

            val cleanMood = draft.moodCondition?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
            val cleanEndOpts = draft.endingOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(5)
            val cleanEndOutcomes = draft.endingOutcomes.map { it.trim().take(400) }.take(cleanEndOpts.size)
            val cleanSeqSteps = draft.sequenceSteps.map { it.trim().take(500) }.filter { it.isNotEmpty() }.take(10)
            val cleanLockHint = draft.lockHint?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
            val cleanLockSalt = draft.lockKeySalt?.trim()?.take(64)?.takeIf { it.isNotEmpty() }
            val cleanLockHash = draft.lockKeyHash?.trim()?.take(128)?.takeIf { it.isNotEmpty() }
            val cleanParentThreadId = draft.parentThreadId?.trim()?.take(128)?.takeIf { it.isNotEmpty() }

            val messageType = when {
                draft.messageType == "mood_delayed" && cleanMood != null && cleanText.isNotEmpty() -> "mood_delayed"
                draft.messageType == "multi_ending" && cleanEndOpts.size >= 2 && cleanText.isNotEmpty() -> "multi_ending"
                draft.messageType == "sequence" && cleanSeqSteps.size >= 2 -> "sequence"
                draft.messageType == "key_locked" && cleanLockSalt != null && cleanLockHash != null && cleanText.isNotEmpty() -> "key_locked"
                draft.messageType == "sticker" && cleanImage != null -> "sticker"
                cleanPollQ != null && cleanPollOpts.size >= 2 -> "poll"
                cleanAudio != null -> "audio"
                cleanFile != null -> "file"
                cleanLocLabel != null -> "location"
                cleanContactName != null -> "contact"
                cleanImage != null -> "image"
                else -> "text"
            }

            require(messageType != "text" || cleanText.isNotEmpty()) { "الرسالة فارغة" }

            val previewText = when (messageType) {
                "mood_delayed" -> "💌 رسالة مؤجلة شعورياً: $cleanMood"
                "multi_ending" -> "🎭 رسالة متعددة النهايات"
                "sequence" -> "🔗 رسالة متسلسلة (${cleanSeqSteps.size} خطوات)"
                "key_locked" -> "🔑 رسالة مقفلة بمفتاح"
                "sticker" -> if (cleanText.isNotEmpty()) "✨ ملصق: $cleanText" else "✨ ملصق"
                "poll" -> "📊 استطلاع: $cleanPollQ"
                "audio" -> "🎤 رسالة صوتية (${draft.audioDurationSec} ث)"
                "file" -> "📎 ملف: $cleanFile"
                "location" -> "📍 موقع: $cleanLocLabel"
                "contact" -> "👤 جهة اتصال: $cleanContactName"
                "image" -> if (cleanText.isNotEmpty()) "📷 $cleanText" else "📷 صورة"
                else -> if (draft.initialVaultHidden) "🔐 رسالة في صندوق المخفية" else cleanText
            }.take(500)

            val expiresAt = if (chat.disappearingSeconds > 0L) {
                System.currentTimeMillis() + chat.disappearingSeconds * 1000L
            } else null

            val messagesCollection = db.collection("chats").document(chat.id).collection("messages")
            val msgRef = if (!customMessageId.isNullOrBlank()) {
                messagesCollection.document(customMessageId.take(128))
            } else {
                messagesCollection.document()
            }
            val msgPayload = mutableMapOf<String, Any?>(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to senderName.trim().take(80).ifEmpty { "أنا" },
                "memberUids" to chat.memberUids,
                "messageType" to messageType,
                "text" to if (messageType == "sequence" && cleanText.isEmpty()) cleanSeqSteps.firstOrNull().orEmpty() else cleanText,
                "imageBase64" to cleanImage,
                "audioBase64" to cleanAudio,
                "audioDurationSec" to if (cleanAudio != null) draft.audioDurationSec.coerceIn(0L, 300L) else null,
                "fileName" to cleanFile,
                "fileSizeBytes" to if (cleanFile != null) draft.fileSizeBytes.coerceIn(0L, 104_857_600L) else null,
                "pollQuestion" to cleanPollQ,
                "pollOptions" to if (cleanPollQ != null) cleanPollOpts else null,
                "pollVotes" to if (cleanPollQ != null) emptyMap<String, Long>() else null,
                "locationLabel" to cleanLocLabel,
                "locationLat" to draft.locationLat,
                "locationLng" to draft.locationLng,
                "sharedContactName" to cleanContactName,
                "sharedContactHandle" to cleanContactHandle,
                "forwardedFromName" to draft.forwardedFromName?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                "edited" to false,
                "expiresAtMillis" to expiresAt,
                "replyToMessageId" to replyTo?.id?.take(128),
                "replyToSenderName" to replyTo?.senderName?.take(80),
                "replyToText" to replyTo?.let {
                    when {
                        it.deleted -> "تم حذف هذه الرسالة"
                        it.text.isNotBlank() -> it.text.take(300)
                        !it.pollQuestion.isNullOrBlank() -> "📊 ${it.pollQuestion}"
                        !it.audioBase64.isNullOrBlank() -> "🎤 رسالة صوتية"
                        !it.fileName.isNullOrBlank() -> "📎 ${it.fileName}"
                        it.messageType == "sticker" -> "✨ ملصق"
                        else -> "📷 صورة"
                    }
                },
                "reactions" to emptyMap<String, String>(),
                "readBy" to listOf(uid),
                "starredBy" to emptyList<String>(),
                "deleted" to false,
                "moodCondition" to cleanMood,
                "releaseAtMillis" to draft.releaseAtMillis?.takeIf { it > 0L },
                "unlockedBy" to if (messageType == "mood_delayed" || messageType == "key_locked") listOf(uid) else null,
                "vaultHiddenBy" to if (draft.initialVaultHidden) chat.memberUids else null,
                "endingOptions" to if (messageType == "multi_ending") cleanEndOpts else null,
                "endingOutcomes" to if (messageType == "multi_ending") cleanEndOutcomes else null,
                "parentThreadId" to cleanParentThreadId,
                "sequenceSteps" to if (messageType == "sequence") cleanSeqSteps else null,
                "sequenceUnlockedCount" to if (messageType == "sequence") 1L else null,
                "lockHint" to cleanLockHint,
                "lockKeySalt" to cleanLockSalt,
                "lockKeyHash" to cleanLockHash,
                "isUrgentKey" to if (draft.isUrgentKey) true else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val updatedUnread = chat.memberUids.associateWith { memberId ->
                if (memberId == uid) 0L else (chat.unreadCountFor(memberId) + 1L)
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            if (cleanParentThreadId == null) {
                batch.update(
                    db.collection("chats").document(chat.id),
                    mapOf(
                        "lastMessageText" to previewText,
                        "lastMessageSenderId" to uid,
                        "lastMessageType" to messageType,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to updatedUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    db.collection("chats").document(chat.id),
                    mapOf("updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            val prevCount = observedMessageCounts[chat.id] ?: 0
            observedMessageCounts[chat.id] = prevCount + 1
            if (prevCount + 1 > MAX_MESSAGES_PER_CHAT) {
                pruneOlderMessagesIfNeeded(chat.id, uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun pruneOlderMessagesIfNeeded(chatId: String, uid: String) {
        try {
            val messagesCol = db.collection("chats").document(chatId).collection("messages")
            val snap = messagesCol.whereArrayContains("memberUids", uid).get().await()
            observedMessageCounts[chatId] = snap.size()
            if (snap.size() <= MAX_MESSAGES_PER_CHAT) return
            val sorted = snap.documents.sortedWith(
                compareBy<DocumentSnapshot> { it.getTimestamp("createdAt") ?: Timestamp(0, 0) }
                    .thenBy { it.id }
            )
            val overflow = sorted.size - MAX_MESSAGES_PER_CHAT
            val deletable = sorted.take(overflow).filter { it.getString("senderId") == uid }
            deletable.chunked(400).forEach { chunk ->
                val delBatch = db.batch()
                chunk.forEach { delBatch.delete(it.reference) }
                delBatch.commit().await()
            }
            observedMessageCounts[chatId] = (snap.size() - deletable.size).coerceAtLeast(0)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort rolling cleanup; avoid failing message delivery on transient prune errors.
        }
    }

    override suspend fun editMessage(chatId: String, message: ChatMessage, newText: String): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            check(message.senderId == uid) { "يمكنك تعديل رسائلك فقط" }
            val clean = newText.trim().take(4000)
            require(clean.isNotEmpty()) { "أدخل نصاً صالحاً" }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "text" to clean,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun votePoll(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            if (optionIndex !in message.pollOptions.indices) return Result.success(Unit)
            val updatedVotes = message.pollVotes.toMutableMap().apply {
                put(uid, optionIndex.toLong())
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "pollVotes" to updatedVotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleReaction(chatId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = if (uid in message.starredBy) {
                message.starredBy.filter { it != uid }
            } else {
                (message.starredBy + uid).distinct().take(25)
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "starredBy" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun unlockSmartMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = (message.unlockedBy + uid).distinct().take(25)
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "unlockedBy" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleVaultHidden(chatId: String, message: ChatMessage, hide: Boolean): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = if (hide) {
                (message.vaultHiddenBy + uid).distinct().take(25)
            } else {
                message.vaultHiddenBy.filter { it != uid }
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "vaultHiddenBy" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun chooseMessageEnding(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            if (optionIndex !in message.endingOptions.indices || message.chosenEndingIndex != null) {
                return Result.success(Unit)
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "chosenEndingIndex" to optionIndex.toLong(),
                        "chosenEndingBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun advanceMessageSequence(chatId: String, message: ChatMessage): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            requireUserId()
            val maxSteps = message.sequenceSteps.size.coerceAtLeast(1).toLong()
            val nextCount = (message.sequenceUnlockedCount + 1L).coerceIn(1L, maxSteps)
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "sequenceUnlockedCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMessageForEveryone(chatId: String, message: ChatMessage): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            check(message.senderId == uid) { "يمكنك حذف رسائلك فقط" }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "text" to "تم حذف هذه الرسالة",
                        "deleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- STATUS UPDATES ---

    override suspend fun postStatus(
        userProfile: UserProfile,
        text: String,
        backgroundColorHex: String,
        contacts: List<Contact>
    ): Result<Unit> = postRichStatus(
        userProfile = userProfile,
        text = text,
        backgroundColorHex = backgroundColorHex,
        contacts = contacts,
        mediaType = "text",
        mediaBase64 = null,
        videoUri = null
    )

    override suspend fun postRichStatus(
        userProfile: UserProfile,
        text: String,
        backgroundColorHex: String,
        contacts: List<Contact>,
        mediaType: String,
        mediaBase64: String?,
        videoUri: String?
    ): Result<Unit> {
        val path = "statuses"
        return try {
            val uid = requireUserId()
            val cleanMediaType = when (mediaType) {
                "image", "video" -> mediaType
                else -> "text"
            }
            val cleanMedia = mediaBase64?.takeIf { it.isNotBlank() && it.length <= 120_000 }
            val cleanVideo = videoUri?.takeIf { it.isNotBlank() }?.take(600)
            val fallbackText = when (cleanMediaType) {
                "video" -> "🎥 حالة فيديو"
                "image" -> "📷 حالة صورة"
                else -> ""
            }
            val cleanText = text.trim().take(500).ifEmpty { fallbackText }
            require(cleanText.isNotEmpty()) { "أدخل نص الحالة أو اختر وسائط" }
            val viewerUids = (listOf(uid) + contacts.filter { !it.blocked }.map { it.contactUid })
                .distinct()
                .take(50)
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "authorName" to userProfile.displayName.trim().take(80).ifEmpty { "أنا" },
                "authorPhotoUrl" to userProfile.photoUrl?.take(500)?.takeIf { it.isNotBlank() },
                "mediaType" to cleanMediaType,
                "mediaBase64" to cleanMedia,
                "videoUri" to cleanVideo,
                "text" to cleanText,
                "backgroundColorHex" to backgroundColorHex,
                "viewerUids" to viewerUids,
                "seenBy" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            db.collection("statuses").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markStatusSeen(status: StatusUpdate): Result<Unit> {
        val path = "statuses/${status.id}"
        return try {
            val uid = requireUserId()
            if (uid in status.seenBy) return Result.success(Unit)
            val updatedSeenBy = (status.seenBy + uid).distinct().take(50)
            db.collection("statuses").document(status.id).update(
                mapOf(
                    "seenBy" to updatedSeenBy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CALLS ---

    override suspend fun startCall(
        callerProfile: UserProfile,
        receiverUid: String,
        receiverName: String,
        callType: String
    ): Result<CallRecord> {
        val path = "calls"
        return try {
            val uid = requireUserId()
            val cleanType = if (callType == "video") "video" else "voice"
            val memberUids = listOf(uid, receiverUid).distinct().take(2)
            val initialStatus = if (uid == receiverUid) "connected" else "ringing"
            val docRef = db.collection("calls").document()
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerProfile.displayName.trim().take(80).ifEmpty { "أنا" },
                "receiverId" to receiverUid,
                "receiverName" to receiverName.trim().take(80).ifEmpty { "مستخدم" },
                "memberUids" to memberUids,
                "callType" to cleanType,
                "status" to initialStatus,
                "durationSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                CallRecord(
                    id = docRef.id,
                    callerId = uid,
                    callerName = callerProfile.displayName,
                    receiverId = receiverUid,
                    receiverName = receiverName,
                    memberUids = memberUids,
                    callType = cleanType,
                    status = initialStatus,
                    durationSeconds = 0L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun answerCall(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to "connected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun rejectCall(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to "missed",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun endCall(callId: String, durationSeconds: Long): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            val safeDuration = durationSeconds.coerceIn(0L, 86400L)
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to "ended",
                    "durationSeconds" to safeDuration,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCall(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeCallSignals(callId: String): Flow<List<CallSignal>> = flow {
        val uid = requireUserId()
        require(callId.isNotBlank()) { "Call ID required" }
        val path = "calls/$callId/signals"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("calls").document(callId)
                    .collection("signals")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            CallSignal::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    override suspend fun sendCallSignal(callId: String, signal: CallSignal): Result<Unit> {
        val path = "calls/$callId/signals"
        return try {
            val uid = requireUserId()
            val cleanType = signal.type.trim().lowercase()
            require(cleanType in setOf("offer", "answer", "candidate")) { "Invalid signal type" }
            val cleanSdp = signal.sdp.take(60_000)
            require(cleanSdp.isNotBlank()) { "Empty signal payload" }
            val docRef = db.collection("calls").document(callId)
                .collection("signals")
                .document(signal.id.takeIf { it.isNotBlank() } ?: db.collection("calls").document().id)
            val payload = mutableMapOf<String, Any>(
                "senderId" to uid,
                "type" to cleanType,
                "sdp" to cleanSdp,
                "createdAt" to FieldValue.serverTimestamp()
            )
            signal.sdpMid?.takeIf { it.isNotBlank() }?.let {
                payload["sdpMid"] = it.take(128)
            }
            signal.sdpMLineIndex?.takeIf { it in 0..32 }?.let {
                payload["sdpMLineIndex"] = it
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearCallSignals(callId: String): Result<Unit> {
        val path = "calls/$callId/signals"
        return try {
            requireUserId()
            val docs = db.collection("calls").document(callId)
                .collection("signals")
                .get()
                .await()
                .documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- UNIFIED SOCIAL PLATFORM (Sections 2-6) ---

    override fun observeSocialPosts(): Flow<List<SocialPost>> = flow {
        val uid = requireUserId()
        emitAll(
            wrapFlow(
                path = "social_posts",
                uid = uid,
                upstream = db.collection("social_posts")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            SocialPost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    override fun observePostComments(postId: String): Flow<List<SocialComment>> = flow {
        val uid = requireUserId()
        require(postId.isNotBlank()) { "Post ID required" }
        val path = "social_posts/$postId/comments"
        emitAll(
            wrapFlow(
                path = path,
                uid = uid,
                upstream = db.collection("social_posts").document(postId)
                    .collection("comments")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            SocialComment::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    override fun observeSocialStories(): Flow<List<SocialStory>> = flow {
        val uid = requireUserId()
        val cutoffMillis = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        emitAll(
            wrapFlow(
                path = "social_stories",
                uid = uid,
                upstream = db.collection("social_stories")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            SocialStory::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).filter { story ->
                            val ts = story.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            ts >= cutoffMillis
                        }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    override fun observeSocialGroups(): Flow<List<SocialGroup>> = flow {
        val uid = requireUserId()
        emitAll(
            wrapFlow(
                path = "social_groups",
                uid = uid,
                upstream = db.collection("social_groups")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            SocialGroup::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.memberCount }
                    }
            )
        )
    }

    override fun observeSocialFollows(): Flow<List<SocialFollow>> = flow {
        val uid = requireUserId()
        emitAll(
            wrapFlow(
                path = "social_follows",
                uid = uid,
                upstream = db.collection("social_follows")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            SocialFollow::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
            )
        )
    }

    override suspend fun createSocialPost(
        author: UserProfile,
        sectionType: String,
        caption: String,
        mediaImagesBase64: List<String>,
        videoUri: String?,
        reelAudioTitle: String?,
        groupId: String?,
        groupName: String?,
        categoryTag: String,
        sharedFromTitle: String?
    ): Result<SocialPost> {
        val path = "social_posts"
        return try {
            val uid = requireUserId()
            val cleanSection = when (sectionType) {
                "media", "reel" -> sectionType
                else -> "community"
            }
            val cleanCaption = caption.trim().take(2000)
            val cleanImages = mediaImagesBase64
                .mapNotNull { it.trim().takeIf { b -> b.isNotBlank() && b.length <= 120_000 } }
                .take(4)
            val cleanVideo = videoUri?.trim()?.takeIf { it.isNotBlank() }?.take(600)
            require(cleanCaption.isNotEmpty() || cleanImages.isNotEmpty() || cleanVideo != null) {
                "أضف نصاً أو صورة أو فيديو للنشر"
            }
            val docRef = db.collection("social_posts").document()
            val payload = mutableMapOf<String, Any?>(
                "authorId" to uid,
                "authorName" to author.displayName.trim().take(80).ifEmpty { "أنا" },
                "authorHandle" to author.handle.trim().take(40),
                "authorPhotoUrl" to author.photoUrl?.take(500)?.takeIf { it.isNotBlank() },
                "authorPhotoBase64" to author.photoBase64?.take(65_000)?.takeIf { it.isNotBlank() },
                "sectionType" to cleanSection,
                "caption" to cleanCaption,
                "mediaImagesBase64" to cleanImages,
                "videoUri" to cleanVideo,
                "reelAudioTitle" to reelAudioTitle?.trim()?.take(80)?.takeIf { it.isNotBlank() },
                "groupId" to groupId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
                "groupName" to groupName?.trim()?.take(80)?.takeIf { it.isNotBlank() },
                "categoryTag" to categoryTag.trim().take(40).ifEmpty { "عام" },
                "sharedFromTitle" to sharedFromTitle?.trim()?.take(140)?.takeIf { it.isNotBlank() },
                "likedBy" to emptyList<String>(),
                "reactionCounts" to emptyMap<String, Long>(),
                "savedBy" to emptyList<String>(),
                "commentCount" to 0L,
                "shareCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(
                SocialPost(
                    id = docRef.id,
                    authorId = uid,
                    authorName = author.displayName.ifBlank { "أنا" },
                    authorHandle = author.handle,
                    authorPhotoUrl = author.photoUrl,
                    authorPhotoBase64 = author.photoBase64,
                    sectionType = cleanSection,
                    caption = cleanCaption,
                    mediaImagesBase64 = cleanImages,
                    videoUri = cleanVideo,
                    reelAudioTitle = reelAudioTitle,
                    groupId = groupId,
                    groupName = groupName,
                    categoryTag = categoryTag.ifBlank { "عام" },
                    sharedFromTitle = sharedFromTitle
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun togglePostReaction(post: SocialPost, reactionKey: String): Result<Unit> {
        val path = "social_posts/${post.id}"
        return try {
            val uid = requireUserId()
            val cleanKey = reactionKey.trim().ifEmpty { "❤️" }.take(8)
            val alreadyLiked = uid in post.likedBy
            val nextLiked = if (alreadyLiked) {
                post.likedBy.filter { it != uid }
            } else {
                (post.likedBy + uid).distinct().take(200)
            }
            val nextCounts = post.reactionCounts.toMutableMap()
            val cur = nextCounts[cleanKey] ?: 0L
            if (alreadyLiked) {
                if (cur <= 1L) nextCounts.remove(cleanKey) else nextCounts[cleanKey] = cur - 1L
            } else {
                nextCounts[cleanKey] = cur + 1L
            }
            db.collection("social_posts").document(post.id).update(
                mapOf(
                    "likedBy" to nextLiked,
                    "reactionCounts" to nextCounts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleSavePost(post: SocialPost): Result<Unit> {
        val path = "social_posts/${post.id}"
        return try {
            val uid = requireUserId()
            val nextSaved = if (uid in post.savedBy) {
                post.savedBy.filter { it != uid }
            } else {
                (post.savedBy + uid).distinct().take(200)
            }
            db.collection("social_posts").document(post.id).update(
                mapOf(
                    "savedBy" to nextSaved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addSocialComment(post: SocialPost, author: UserProfile, text: String): Result<Unit> {
        val path = "social_posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(1000)
            require(clean.isNotEmpty()) { "أدخل نص التعليق" }
            val commentRef = db.collection("social_posts").document(post.id)
                .collection("comments").document()
            val payload = mutableMapOf<String, Any?>(
                "postId" to post.id,
                "authorId" to uid,
                "authorName" to author.displayName.trim().take(80).ifEmpty { "أنا" },
                "authorHandle" to author.handle.trim().take(40),
                "authorPhotoBase64" to author.photoBase64?.take(65_000)?.takeIf { it.isNotBlank() },
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            commentRef.set(payload).await()
            db.collection("social_posts").document(post.id).update(
                mapOf(
                    "commentCount" to (post.commentCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun sharePostToChat(
        post: SocialPost,
        chat: ChatThread,
        senderName: String
    ): Result<Unit> {
        val path = "social_posts/${post.id}"
        return try {
            requireUserId()
            val sectionName = when (post.sectionType) {
                "media" -> "قسم الصور والألبومات"
                "reel" -> "قسم الريلز"
                else -> "قسم المجتمع"
            }
            val snippet = buildString {
                append("🔗 مشاركة من $sectionName (@${post.authorHandle.ifBlank { post.authorName }})")
                if (post.caption.isNotBlank()) {
                    append("\n")
                    append(post.caption.take(300))
                }
            }
            val sent = sendRichMessage(
                chat = chat,
                senderName = senderName,
                draft = MessageContentDraft(
                    messageType = if (post.mediaImagesBase64.isNotEmpty()) "image" else "text",
                    text = snippet,
                    imageBase64 = post.mediaImagesBase64.firstOrNull(),
                    forwardedFromName = post.authorName
                )
            )
            if (sent.isFailure) return sent
            db.collection("social_posts").document(post.id).update(
                mapOf(
                    "shareCount" to (post.shareCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun crossPostToSection(
        post: SocialPost,
        targetSection: String,
        author: UserProfile
    ): Result<SocialPost> {
        val originLabel = when (post.sectionType) {
            "media" -> "قسم الصور"
            "reel" -> "قسم الريلز"
            else -> "قسم المجتمع"
        }
        val created = createSocialPost(
            author = author,
            sectionType = targetSection,
            caption = post.caption,
            mediaImagesBase64 = post.mediaImagesBase64,
            videoUri = post.videoUri,
            reelAudioTitle = post.reelAudioTitle,
            categoryTag = post.categoryTag,
            sharedFromTitle = "مُعاد نشره من $originLabel • ${post.authorName}"
        )
        if (created.isSuccess) {
            try {
                db.collection("social_posts").document(post.id).update(
                    mapOf(
                        "shareCount" to (post.shareCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
            }
        }
        return created
    }

    override suspend fun deleteSocialPost(postId: String): Result<Unit> {
        val path = "social_posts/$postId"
        return try {
            requireUserId()
            db.collection("social_posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createSocialStory(
        author: UserProfile,
        mediaType: String,
        text: String,
        backgroundHex: String,
        imageBase64: String?,
        videoUri: String?
    ): Result<Unit> {
        val path = "social_stories"
        return try {
            val uid = requireUserId()
            val cleanType = when (mediaType) {
                "image", "video" -> mediaType
                else -> "text"
            }
            val cleanText = text.trim().take(400).ifEmpty {
                when (cleanType) {
                    "video" -> "🎥 قصة فيديو"
                    "image" -> "📷 قصة صورة"
                    else -> "✨ لحظة جديدة"
                }
            }
            val payload = mutableMapOf<String, Any?>(
                "authorId" to uid,
                "authorName" to author.displayName.trim().take(80).ifEmpty { "أنا" },
                "authorPhotoBase64" to author.photoBase64?.take(65_000)?.takeIf { it.isNotBlank() },
                "mediaType" to cleanType,
                "imageBase64" to imageBase64?.take(120_000)?.takeIf { it.isNotBlank() },
                "videoUri" to videoUri?.take(600)?.takeIf { it.isNotBlank() },
                "text" to cleanText,
                "backgroundHex" to backgroundHex,
                "seenBy" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            db.collection("social_stories").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markSocialStorySeen(story: SocialStory): Result<Unit> {
        val path = "social_stories/${story.id}"
        return try {
            val uid = requireUserId()
            if (uid in story.seenBy) return Result.success(Unit)
            val updated = (story.seenBy + uid).distinct().take(200)
            db.collection("social_stories").document(story.id).update(
                mapOf(
                    "seenBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSocialStory(storyId: String): Result<Unit> {
        val path = "social_stories/$storyId"
        return try {
            requireUserId()
            db.collection("social_stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createSocialGroup(
        creator: UserProfile,
        name: String,
        description: String,
        category: String,
        coverHex: String
    ): Result<SocialGroup> {
        val path = "social_groups"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "أدخل اسم المجموعة" }
            val cleanDesc = description.trim().take(400)
            val cleanCat = category.trim().take(40).ifEmpty { "عام" }
            val docRef = db.collection("social_groups").document()
            val payload = mapOf(
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to cleanCat,
                "coverHex" to coverHex,
                "creatorId" to uid,
                "memberUids" to listOf(uid),
                "memberCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                SocialGroup(
                    id = docRef.id,
                    name = cleanName,
                    description = cleanDesc,
                    category = cleanCat,
                    coverHex = coverHex,
                    creatorId = uid,
                    memberUids = listOf(uid),
                    memberCount = 1L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleJoinSocialGroup(group: SocialGroup): Result<Unit> {
        val path = "social_groups/${group.id}"
        return try {
            val uid = requireUserId()
            val nextMembers = if (uid in group.memberUids) {
                if (group.memberUids.size <= 1) group.memberUids else group.memberUids.filter { it != uid }
            } else {
                (group.memberUids + uid).distinct().take(500)
            }
            db.collection("social_groups").document(group.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "memberCount" to nextMembers.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleFollowUser(
        follower: UserProfile,
        targetUid: String,
        targetName: String,
        targetHandle: String
    ): Result<Boolean> {
        val uid = requireUserId()
        require(targetUid.isNotBlank() && targetUid != uid) { "معرّف المستخدم غير صالح" }
        val edgeId = "${uid}_${targetUid}"
        val path = "social_follows/$edgeId"
        return try {
            val docRef = db.collection("social_follows").document(edgeId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val payload = mapOf(
                    "followerUid" to uid,
                    "targetUid" to targetUid,
                    "followerName" to follower.displayName.trim().take(80).ifEmpty { "أنا" },
                    "targetName" to targetName.trim().take(80).ifEmpty { "مستخدم" },
                    "targetHandle" to targetHandle.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeHandle(raw: String): String {
        val cleaned = raw.lowercase().replace(Regex("[^a-z0-9_]"), "_").trim('_')
        return cleaned.ifEmpty { "user" }
    }

    companion object {
        private val HANDLE_REGEX = Regex("^[a-z0-9_]{3,30}$")
    }
}
