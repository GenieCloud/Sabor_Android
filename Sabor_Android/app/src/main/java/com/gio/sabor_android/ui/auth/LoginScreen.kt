package com.gio.sabor_android.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gio.sabor_android.R
import com.gio.sabor_android.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    authViewModel: AuthViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onLoginSuccess: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onNavigateToSignUp: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var resetEmailInput by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = SaborWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Sabor Logo Image
            Image(
                painter = painterResource(id = R.mipmap.sabor_logo_asset),
                contentDescription = "Sabor Logo",
                modifier = Modifier.size(80.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Sabor",
                color = AvocadoGreen,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Welcome! Please sign in to continue.",
                color = AvocadoGreen.copy(alpha = 0.7f),
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Email Input
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    if (authViewModel.errorMessage != null) {
                        authViewModel.clearAuthMessages()
                    }
                },
                label = { Text("Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Password Input
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    if (authViewModel.errorMessage != null) {
                        authViewModel.clearAuthMessages()
                    }
                },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Forgot Password trigger
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                TextButton(
                    onClick = {
                        authViewModel.clearAuthMessages()
                        resetEmailInput = email
                        showForgotPasswordDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Forgot Password?",
                        color = AvocadoGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Show reset confirmation or error message
            if (authViewModel.resetMessage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = authViewModel.resetMessage!!,
                    color = AvocadoGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            } else if (authViewModel.errorMessage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = authViewModel.errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Sign In Button with Loading State
            Button(
                onClick = {
                    if (email.isNotBlank() && password.isNotBlank()) {
                        authViewModel.login(email, password, onLoginSuccess)
                    }
                },
                enabled = !authViewModel.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NarangaOrange)
            ) {
                if (authViewModel.isLoading) {
                    CircularProgressIndicator(color = SaborWhite, modifier = Modifier.size(24.dp))
                } else {
                    Text(
                        text = "Sign In",
                        color = SaborWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Divider text (OR)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = AvocadoGreen.copy(alpha = 0.3f))
                Text(
                    text = "  or  ",
                    color = AvocadoGreen.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = AvocadoGreen.copy(alpha = 0.3f))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Continue with Google Button
            OutlinedButton(
                onClick = { onGoogleSignInClick() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SaborWhite,
                    contentColor = AvocadoGreen
                )
            ) {
                Text(
                    text = "Continue with Google",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Navigate to Sign Up link
            TextButton(onClick = {
                authViewModel.clearAuthMessages()
                onNavigateToSignUp()
            }) {
                Text(
                    text = "Don't have an account? Sign Up",
                    color = NarangaOrange,
                    fontSize = 14.sp
                )
            }
        }
    }

    if (showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!authViewModel.isLoading) {
                    showForgotPasswordDialog = false
                    authViewModel.clearAuthMessages()
                }
            },
            containerColor = SaborWhite,
            title = {
                Text(
                    text = "Reset Password",
                    color = AvocadoGreen,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Enter the email associated with your Sabor account and we'll send a reset link.",
                        color = AvocadoGreen.copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = resetEmailInput,
                        onValueChange = {
                            resetEmailInput = it
                            if (authViewModel.errorMessage != null) {
                                authViewModel.clearAuthMessages()
                            }
                        },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    if (authViewModel.errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = authViewModel.errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                    if (authViewModel.resetMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = authViewModel.resetMessage!!,
                            color = AvocadoGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        authViewModel.sendPasswordReset(resetEmailInput)
                    },
                    enabled = !authViewModel.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = NarangaOrange),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (authViewModel.isLoading) {
                        CircularProgressIndicator(
                            color = SaborWhite,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Send Link", color = SaborWhite)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showForgotPasswordDialog = false
                        authViewModel.clearAuthMessages()
                    },
                    enabled = !authViewModel.isLoading
                ) {
                    Text(
                        text = if (authViewModel.resetMessage != null) "Done" else "Cancel",
                        color = AvocadoGreen
                    )
                }
            }
        )
    }
}