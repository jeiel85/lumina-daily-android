package com.jeiel85.luminadaily

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.ZoneId

class OldLine(val text: String, val author: String, val day: LocalDate?)

/**
 * 로그인한 사람의 기록. 1.x 와 같은 자리(users/{uid})를 쓰고, 2.0 의 장은 하위 모음 pages 에 둔다.
 * 1.x 의 로그인은 네이티브 Firebase Auth 에 남아 있어 업데이트해도 그대로 이어진다.
 */
object Cloud {
    private val auth get() = FirebaseAuth.getInstance()
    private val db by lazy { FirebaseFirestore.getInstance(FirebaseApp.getInstance(), "lumina-daily") }
    val mail: String? get() = auth.currentUser?.email
    val signedIn: Boolean get() = auth.currentUser != null
    private fun me() = db.collection("users").document(checkNotNull(auth.currentUser).uid)

    private suspend fun credential(a: Activity) = CredentialManager.create(a).getCredential(
        a, GetCredentialRequest(listOf(GetSignInWithGoogleOption.Builder(a.getString(R.string.default_web_client_id)).build())),
    ).credential.let { GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(it.data).idToken, null) }

    suspend fun signIn(a: Activity) { auth.signInWithCredential(credential(a)).await() }

    suspend fun signOut(a: Activity) {
        auth.signOut()
        CredentialManager.create(a).clearCredentialState(ClearCredentialStateRequest())
    }

    /** 1.x 설정을 한 번 옮기고, 펼친 장과 간직한 장을 양쪽에 맞춘다. 알림 시각이 옮겨졌으면 true. */
    suspend fun sync(s: Store): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        var reminded = false
        val doc = me().get().await()
        if (s.movedFrom != uid) {
            if (s.chosenLang == null) doc.getString("language")?.takeIf { it in LANGS }?.let { s.chosenLang = it }
            if (s.remindAt < 0 && doc.getBoolean("isSubscribed") == true) minutes(doc.getString("notificationTime"))?.let { s.remindAt = it; s.askedReminder = true; reminded = true }
        }
        val there = me().collection("pages").get().await().documents.mapNotNull { d -> d.getString("page")?.let { p -> d.id.toLongOrNull()?.let { it to p } } }.toMap()
        there.forEach { (d, p) -> s.putSeen(d, p) }
        val marks = (doc.get("keeps") as? Map<*, *>).orEmpty().entries.mapNotNull { (id, v) ->
            if (id is String && v is Number && v.toLong() != 0L) id to Store.Mark(v.toLong() > 0, kotlin.math.abs(v.toLong())) else null
        }.toMap()
        val newer = s.merge(marks).mapValues { (_, m) -> if (m.on) m.at else -m.at }
        val missing = s.seen - there.keys
        for (part in missing.entries.chunked(400)) {
            val b = db.batch()
            for ((d, p) in part) b.set(me().collection("pages").document(d.toString()), mapOf("page" to p))
            b.commit().await()
        }
        me().set(mapOf("keeps" to newer, "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge()).await()
        s.movedFrom = uid
        return reminded
    }

    suspend fun old(): List<OldLine> = me().collection("history").orderBy("createdAt", Query.Direction.DESCENDING).limit(500).get().await().documents.mapNotNull { d ->
        val text = d.getString("text") ?: return@mapNotNull null
        OldLine(text, d.getString("author").orEmpty(), d.getTimestamp("createdAt")?.toDate()?.toInstant()?.atZone(ZoneId.systemDefault())?.toLocalDate())
    }

    /** 계정과 서버 기록을 지운다. 먼저 다시 로그인해 두어야 마지막 단계에서 계정만 남는 일이 없다. */
    suspend fun erase(a: Activity) {
        val user = checkNotNull(auth.currentUser)
        user.reauthenticate(credential(a)).await()
        for (name in listOf("history", "pages")) while (true) {
            val some = me().collection(name).limit(400).get().await().documents
            if (some.isEmpty()) break
            val b = db.batch(); some.forEach { b.delete(it.reference) }; b.commit().await()
        }
        me().delete().await()
        user.delete().await()
    }

    fun minutes(t: String?): Int? = t?.split(':')?.takeIf { it.size == 2 }?.let { (h, m) ->
        val x = h.toIntOrNull(); val y = m.toIntOrNull()
        if (x != null && y != null && x in 0..23 && y in 0..59) x * 60 + y else null
    }
}
