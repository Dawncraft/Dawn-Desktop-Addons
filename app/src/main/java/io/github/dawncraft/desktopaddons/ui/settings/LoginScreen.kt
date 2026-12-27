package io.github.dawncraft.desktopaddons.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.dawncraft.desktopaddons.R
import io.github.dawncraft.desktopaddons.api.UserApi
import io.github.dawncraft.desktopaddons.util.openUrl
import io.github.dawncraft.desktopaddons.util.toast
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

@get:StringRes
private val UserApi.LoginResult.message: Int
    get() = when (this) {
        UserApi.LoginResult.SUCCESS -> R.string.login_success
        UserApi.LoginResult.ALREADY_LOGIN -> R.string.already_login
        UserApi.LoginResult.INVALID_USERNAME -> R.string.invalid_account
        UserApi.LoginResult.INVALID_PASSWORD -> R.string.invalid_password
        UserApi.LoginResult.WRONG_USER_OR_PASSWORD -> R.string.wrong_user_or_password
        UserApi.LoginResult.ERROR -> R.string.login_error
    }

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    viewModel: LoginViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val resetUrl = stringResource(R.string.reset_password_url)

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = stringResource(R.string.fragment_login),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.padding(start = 12.dp),
                    ) {
                        Symbol(symbol = MiuixIcons.Symbol.Back, contentDescription = null)
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = state.account,
                        onValueChange = viewModel::updateAccount,
                        label = stringResource(R.string.account),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        value = state.password,
                        onValueChange = viewModel::updatePassword,
                        label = stringResource(R.string.password),
                        singleLine = true,
                        visualTransformation = if (state.passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        trailingIcon = {
                            IconButton(
                                onClick = viewModel::togglePasswordVisible,
                                modifier = Modifier.padding(end = 4.dp),
                            ) {
                                Symbol(
                                    symbol = if (state.passwordVisible) MiuixIcons.Symbol.Hide else MiuixIcons.Symbol.Show,
                                    contentDescription = null,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.forget_password),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.End)
                            .clickable { context.openUrl(resetUrl) },
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        text = if (state.isLoggingIn) {
                            stringResource(R.string.logging_in)
                        } else {
                            stringResource(R.string.login)
                        },
                        enabled = !state.isLoggingIn,
                        onClick = {
                            viewModel.login { result ->
                                context.toast(result.message)
                                if (result == UserApi.LoginResult.SUCCESS) {
                                    onBack()
                                }
                            }
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            HorizontalDivider()

            Text(
                text = stringResource(R.string.third_login),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            ) {
                IconButton(onClick = { context.toast("下次一定(逃") }) {
                    Image(
                        imageVector = LoginIcons.Qq,
                        contentDescription = stringResource(R.string.login_use_qq),
                        modifier = Modifier.size(36.dp),
                    )
                }
                IconButton(onClick = { context.toast("这辈子大概都不会支持微信的吧") }) {
                    Image(
                        imageVector = LoginIcons.WeChat,
                        contentDescription = stringResource(R.string.login_use_wechat),
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
    }
}
