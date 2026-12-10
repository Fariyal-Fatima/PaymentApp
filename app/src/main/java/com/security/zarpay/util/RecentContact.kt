package com.security.zarpay.util

import com.security.zarpay.repository.TransactionItem
import com.security.zarpay.ui.model.Contact

fun recentContacts(txns: List<TransactionItem>, myUid: String): List<Contact> =
    txns.filter {
        it.senderId == myUid &&
                it.receiverId.isNotBlank() &&
                it.status != "FAILED"
    }
        .groupBy { it.receiverId }
        .map { (id, list) ->
            val name = list.sortedByDescending { it.timestamp }
                .map { it.receiverName }
                .firstOrNull { it.isNotBlank() } ?: "ZarPay user"
            val latest = list.maxOf { it.timestamp }
            latest to Contact(
                name = name,
                upiId = id,
                timesUsed = list.size,
                avatarColor = avatarColorFor(name),
                subtitle = "Recent"
            )
        }
        .sortedByDescending { it.first }
        .take(5)
        .map { it.second }