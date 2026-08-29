package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.platform.AppResult

interface SecureDataEraser {
    suspend fun eraseAll(): AppResult<Unit>
}
