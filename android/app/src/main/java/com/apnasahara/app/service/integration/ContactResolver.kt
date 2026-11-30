package com.apnasahara.app.service.integration

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.apnasahara.app.domain.model.EmergencyContact
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

data class ContactMatch(
    val name: String,
    val phoneNumber: String,
    val confidence: Float,
    val recordId: String = "$name|${phoneNumber.filter(Char::isDigit)}"
)

enum class ContactMatchKind { EXACT, HIGH_CONFIDENCE, CLOSE_SUGGESTION, AMBIGUOUS, PHONE_MISMATCH, NONE }

data class ContactResolution(
    val kind: ContactMatchKind,
    val matches: List<ContactMatch>
) {
    val uniqueMatch: ContactMatch?
        get() = matches.singleOrNull().takeIf {
            kind == ContactMatchKind.EXACT || kind == ContactMatchKind.HIGH_CONFIDENCE
        }
}

/** Compares names only; the original saved name and phone number are never changed. */
object ContactNameMatcher {
    private val mummaAliases = setOf("mumma", "mummy", "mamma", "mom", "mommy", "mother", "मम्मा", "मम्मी", "माँ", "मां")
    private val mamaAliases = setOf("mama", "mamaji", "mamu", "मामा", "मामाजी", "मामू")

    fun normalize(value: String): String {
        val normalized = Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase()
        val result = StringBuilder(normalized.length)
        var previousWasSpace = true
        var offset = 0
        while (offset < normalized.length) {
            val codePoint = normalized.codePointAt(offset)
            offset += Character.charCount(codePoint)
            if (codePoint in 0xFE00..0xFE0F || codePoint == 0x20E3) continue
            val type = Character.getType(codePoint)
            val keep = Character.isLetterOrDigit(codePoint) ||
                type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt()
            if (keep) {
                result.appendCodePoint(codePoint)
                previousWasSpace = false
            } else if (!previousWasSpace && result.isNotEmpty()) {
                result.append(' ')
                previousWasSpace = true
            }
        }
        return result.toString().trim()
    }

    fun score(query: String, savedName: String): Float {
        val q = normalize(query)
        val target = normalize(savedName)
        if (q.isBlank() || target.isBlank()) return 0f
        if (q == target) return 1f

        val queryTokens = q.split(' ').filter(String::isNotBlank)
        val targetTokens = target.split(' ').filter(String::isNotBlank)
        val queryFamily = familyGroup(q)
        val targetFamily = targetTokens.mapNotNull(::familyGroup).toSet()
        if (queryTokens.size == 1 && queryFamily != null) {
            return if (targetFamily.contains(queryFamily)) 0.94f else 0f
        }
        // Do not let general edit distance cross the Mumma/Mummy vs Mama distinction.
        if (queryTokens.any { familyGroup(it) != null } || targetTokens.any { familyGroup(it) != null }) return 0f

        if (targetTokens.any { it == q }) return 0.96f
        if (targetTokens.any { it.startsWith(q) } || target.startsWith(q)) return 0.86f
        val tokenScore = queryTokens.maxOfOrNull { qToken ->
            targetTokens.maxOfOrNull { tToken -> similarity(qToken, tToken) } ?: 0f
        } ?: 0f
        val wholeScore = similarity(q, target)
        return max(tokenScore * 0.92f, wholeScore)
    }

    private fun familyGroup(value: String): Int? = when (value) {
        in mummaAliases -> 1
        in mamaAliases -> 2
        else -> null
    }

    private fun similarity(a: String, b: String): Float {
        val left = a.codePoints().toArray()
        val right = b.codePoints().toArray()
        val maxLength = max(left.size, right.size)
        if (maxLength == 0) return 1f
        val distance = levenshtein(left, right)
        return 1f - distance.toFloat() / maxLength
    }

    private fun levenshtein(left: IntArray, right: IntArray): Int {
        var costs = IntArray(right.size + 1) { it }
        for (i in left.indices) {
            val next = IntArray(right.size + 1)
            next[0] = i + 1
            for (j in right.indices) {
                val replace = costs[j] + if (left[i] == right[j]) 0 else 1
                next[j + 1] = min(min(next[j] + 1, costs[j + 1] + 1), replace)
            }
            costs = next
        }
        return costs[right.size]
    }
}

class ContactResolver(private val context: Context) {

    fun hasContactsPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED

    fun resolve(query: String, fallbackContacts: List<EmergencyContact> = emptyList()): ContactResolution =
        resolveCandidates(query, candidateContacts(fallbackContacts))

    fun availableContacts(fallbackContacts: List<EmergencyContact> = emptyList()): List<ContactMatch> =
        candidateContacts(fallbackContacts)
            .filter { it.phoneNumber.isNotBlank() }
            .distinctBy(ContactMatch::recordId)

    fun resolveCandidates(query: String, candidates: List<ContactMatch>, preferExact: Boolean = false): ContactResolution {
        return matchCandidates(query, candidates, preferExact)
    }

    companion object {
        fun matchCandidates(query: String, candidates: List<ContactMatch>, preferExact: Boolean = false): ContactResolution {
            return Matcher.match(query, candidates, preferExact)
        }

        fun resolveNamedRecipient(
            query: String,
            candidates: List<ContactMatch>,
            suppliedPhone: String?
        ): ContactResolution {
            val resolution = matchCandidates(query, candidates)
            val selected = resolution.uniqueMatch ?: return resolution
            if (!suppliedPhone.isNullOrBlank() && !phoneNumbersMatch(suppliedPhone, selected.phoneNumber)) {
                return ContactResolution(ContactMatchKind.PHONE_MISMATCH, listOf(selected))
            }
            return resolution
        }

        fun phoneNumbersMatch(first: String, second: String): Boolean =
            normalizeIndianPhone(first) == normalizeIndianPhone(second) && normalizeIndianPhone(first).isNotEmpty()

        private fun normalizeIndianPhone(value: String): String {
            val digits = value.filter(Char::isDigit)
            return when {
                digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
                digits.length == 11 && digits.startsWith('0') -> digits.drop(1)
                else -> digits
            }
        }
    }

    private fun candidateContacts(fallbackContacts: List<EmergencyContact>): List<ContactMatch> {
        val candidates = mutableListOf<ContactMatch>()
        fallbackContacts.forEach { contact ->
            val stableContactId = contact.id.takeIf { it != 0L }?.toString()
                ?: ContactNameMatcher.normalize("${contact.name}:${contact.relationship}")
            val recordId = "emergency:$stableContactId:${contact.phoneNumber.filter(Char::isDigit)}"
            candidates += ContactMatch(contact.name, contact.phoneNumber, 0f, recordId)
            if (contact.relationship.isNotBlank()) {
                candidates += ContactMatch("${contact.name} (${contact.relationship})", contact.phoneNumber, 0f, recordId)
            }
        }
        if (!hasContactsPermission()) return candidates
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID
        )
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val contactIdIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                if (nameIndex >= 0 && numberIndex >= 0 && contactIdIndex >= 0) while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIndex)?.trim().orEmpty()
                    val number = cursor.getString(numberIndex)?.trim().orEmpty()
                    val contactId = cursor.getLong(contactIdIndex)
                    if (name.isNotBlank() && number.isNotBlank()) {
                        val normalizedNumber = number.filter(Char::isDigit)
                        candidates += ContactMatch(name, number, 0f, "android:$contactId:$normalizedNumber")
                    }
                }
            }
        } catch (_: SecurityException) {
            // Permission may be revoked while the provider query is running.
        }
        return candidates
    }

}

private object Matcher {
    fun match(query: String, candidates: List<ContactMatch>, preferExact: Boolean): ContactResolution {
        if (ContactNameMatcher.normalize(query).isBlank()) return ContactResolution(ContactMatchKind.NONE, emptyList())
        val bestByRecord = LinkedHashMap<String, ContactMatch>()
        candidates.forEach { candidate ->
            if (candidate.phoneNumber.any(Char::isDigit)) {
                val score = ContactNameMatcher.score(query, candidate.name)
                if (score > (bestByRecord[candidate.recordId]?.confidence ?: 0f)) {
                    bestByRecord[candidate.recordId] = candidate.copy(confidence = score)
                }
            }
        }
        val exactMatches = bestByRecord.values.filter { it.confidence == 1f }
        if (preferExact && exactMatches.size == 1) return ContactResolution(ContactMatchKind.EXACT, exactMatches)
        if (preferExact && exactMatches.size > 1) return ContactResolution(ContactMatchKind.AMBIGUOUS, exactMatches)
        val ranked = bestByRecord.values.filter { it.confidence >= 0.62f }.sortedByDescending(ContactMatch::confidence)
        if (ranked.isEmpty()) return ContactResolution(ContactMatchKind.NONE, emptyList())
        val plausible = ranked.filter { it.confidence >= 0.72f }
        if (plausible.size > 1) return ContactResolution(ContactMatchKind.AMBIGUOUS, plausible)
        val best = ranked.first()
        val kind = when {
            best.confidence == 1f -> ContactMatchKind.EXACT
            best.confidence >= 0.84f -> ContactMatchKind.HIGH_CONFIDENCE
            else -> ContactMatchKind.CLOSE_SUGGESTION
        }
        return ContactResolution(kind, listOf(best))
    }
}
