package com.tomasrepcik.shipwing.feature.settings.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult

interface SecureDataEraser {
    suspend fun eraseAll(): AppResult<Unit>
}
