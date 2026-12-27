package io.github.dawncraft.desktopaddons.api

import io.github.dawncraft.desktopaddons.util.apiCall

object UserApi {
    enum class LoginResult {
        SUCCESS,
        ALREADY_LOGIN,
        INVALID_USERNAME,
        INVALID_PASSWORD,
        WRONG_USER_OR_PASSWORD,
        ERROR,
    }

    suspend fun login(username: String, password: String): LoginResult {
        if (username.isEmpty()) return LoginResult.INVALID_USERNAME
        if (password.isEmpty()) return LoginResult.INVALID_PASSWORD
        return apiCall {
            when (DawnApi.login(username, password)) {
                0 -> LoginResult.SUCCESS
                1001 -> LoginResult.INVALID_USERNAME
                1002 -> LoginResult.INVALID_PASSWORD
                1010 -> LoginResult.WRONG_USER_OR_PASSWORD
                1011 -> LoginResult.ALREADY_LOGIN
                else -> LoginResult.ERROR
            }
        }.getOrDefault(LoginResult.ERROR)
    }

    suspend fun logout(): Boolean = apiCall { DawnApi.logout() }.isSuccess
}
