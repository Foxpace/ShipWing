package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.components

import com.tomasrepcik.shipwing.core.model.Account
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountType

internal fun createAccountEmailIconLabels(accounts: List<Account>): Map<AccountId, String> {
    val uniqueAccounts = accounts.distinctBy(Account::id)
    val normalizedEmails = uniqueAccounts.associate { account -> account.id to account.email.trim().lowercase() }
    val duplicateEmails = normalizedEmails.values.groupingBy { email -> email }.eachCount()

    val labels = uniqueAccounts.map { account ->
        val email = normalizedEmails.getValue(account.id)
        EmailIconLabel(
            accountId = account.id,
            email = email,
            accountType = account.type,
            includeAccountType = duplicateEmails.getValue(email) > 1,
        )
    }

    while (labels.haveDuplicates()) {
        val duplicateLabels = labels.groupBy(EmailIconLabel::value)
            .filterValues { matchingLabels -> matchingLabels.size > 1 }
            .keys

        labels.filter { label -> label.value in duplicateLabels }
            .forEach(EmailIconLabel::addDisambiguatingLetter)
    }

    return labels.associate { label -> label.accountId to label.value.uppercase() }
}

private fun List<EmailIconLabel>.haveDuplicates(): Boolean =
    map(EmailIconLabel::value).distinct().size != size

private class EmailIconLabel(
    val accountId: AccountId,
    private val email: String,
    private val accountType: AccountType,
    private var includeAccountType: Boolean,
) {
    private var length = 1
    private var accountIdLength = 0

    val value: String
        get() {
            val emailLabel = email.take(length).ifEmpty { "?" }
            val accountTypeLabel = if (includeAccountType) accountType.disambiguatingLetter else ""
            return emailLabel + accountTypeLabel + accountId.value.lowercase().take(accountIdLength)
        }

    fun addDisambiguatingLetter() {
        when {
            length < email.length -> length += 1
            !includeAccountType -> includeAccountType = true
            accountIdLength < accountId.value.length -> accountIdLength += 1
        }
    }
}

private val AccountType.disambiguatingLetter: String
    get() = when (this) {
        AccountType.GOOGLE -> "g"
        AccountType.SERVICE_ACCOUNT -> "s"
    }
