package com.tomasrepcik.shipwing.accounts.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account

@Composable
internal fun AccountList(
    accounts: List<Account>,
    onRemove: (AccountId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconLabelsByAccountId = createAccountEmailIconLabels(accounts)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ShipWingSpacing.screen,
            top = ShipWingSpacing.screen,
            end = ShipWingSpacing.screen,
            bottom = ShipWingSpacing.section,
        ),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.screen),
    ) {
        items(accounts, key = { account -> account.id.value }) { account ->
            AccountCard(
                account = account,
                iconLabel = iconLabelsByAccountId.getValue(account.id),
                onRemove = { onRemove(account.id) },
            )
        }
    }
}
