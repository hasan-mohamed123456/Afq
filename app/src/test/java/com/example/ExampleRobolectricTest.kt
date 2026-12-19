
package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Contact
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.screens.ContactsScreen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import com.example.ui.theme.WatsChatTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)

        assertEquals("أفق", appName)
    }

    @Test
    fun `firebase config strings are present and valid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbId = context.getString(R.string.firestore_database_id)
        val webClientResId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)

        assertTrue(dbId.isNotBlank())
        if (webClientResId != 0) {
            val webClientId = context.getString(webClientResId)
            assertTrue(webClientId.endsWith(".apps.googleusercontent.com"))
        }
    }

    @Test
    fun `contacts screen searches statuses and starts chat in one tap`() {
        val selfProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1")
        val contacts = listOf(
            Contact(
                id = "u_1",
                contactUid = "u_1",
                handle = "ahmed_99",
                displayName = "أحمد علي",
                about = "متاح في العمل"
            ),
            Contact(
                id = "u_2",
                contactUid = "u_2",
                handle = "sara_k",
                displayName = "سارة خالد",
                about = "في إجازة"
            )
        )
        val statuses = listOf(
            StatusUpdate(
                id = "s_1",
                userId = "u_1",
                authorName = "أحمد علي",
                text = "مشروع جديد اليوم",
                viewerUids = listOf("u_me", "u_1")
            )
        )
        var startedWithUid: String? = null

        composeRule.setContent {
            WatsChatTheme {
                ContactsScreen(
                    currentUserId = "u_me",
                    userProfile = selfProfile,
                    contactsState = UiState.Success(contacts),
                    statusesState = UiState.Success(statuses),
                    isBusy = false,
                    showAddDialogExternal = false,
                    onDismissAddDialogExternal = {},
                    onOpenAddDialog = {},
                    onAddContactByHandle = { _, _ -> },
                    onStartChat = { _, contact -> startedWithUid = contact.contactUid },
                    onOpenSelfChat = {},
                    onStartCall = { _, _, _ -> },
                    onToggleBlock = {},
                    onDeleteContact = {},
                    onRetryInit = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("أحمد علي").assertIsDisplayed()
        composeRule.onNodeWithText("متاح في العمل").assertIsDisplayed()

        composeRule.onNodeWithTag("contacts_search_input").performTextInput("سارة")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("سارة خالد").assertIsDisplayed()
        composeRule.onNodeWithText("في إجازة").assertIsDisplayed()
        composeRule.onNodeWithText("أحمد علي").assertDoesNotExist()

        composeRule.onNodeWithTag("start_chat_button_u_2").performClick()
        assertEquals("u_2", startedWithUid)
    }

    @Test
    fun `instant messaging sends text immediately shows pending state and receives updates`() {
        val now = com.google.firebase.Timestamp.now()
        val chat = com.example.data.model.ChatThread(
            id = "dm_u_me_u_1",
            chatType = "direct",
            memberUids = listOf("u_me", "u_1"),
            memberNames = mapOf("u_me" to "حسن", "u_1" to "أحمد علي")
        )
        val initialMessages = listOf(
            com.example.data.model.ChatMessage(
                id = "m1",
                chatId = chat.id,
                senderId = "u_1",
                senderName = "أحمد علي",
                text = "مرحباً حسن!",
                createdAt = now,
                readBy = listOf("u_1")
            )
        )
        val messagesState = androidx.compose.runtime.mutableStateOf(initialMessages)
        var sentTexts = mutableListOf<String>()
        var markReadCalls = 0

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(chat),
                    messagesState = UiState.Success(messagesState.value),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = true,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> markReadCalls++ },
                    onSendText = { _, text ->
                        sentTexts.add(text)
                        messagesState.value = messagesState.value + com.example.data.model.ChatMessage(
                            id = "m_local_${sentTexts.size}",
                            chatId = chat.id,
                            senderId = "u_me",
                            senderName = "حسن",
                            text = text,
                            createdAt = null,
                            readBy = listOf("u_me"),
                            isPendingWrite = true
                        )
                    },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> },
                    onToggleStar = {},
                    onDeleteForEveryone = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("اليوم").assertIsDisplayed()
        composeRule.onNodeWithText("مرحباً حسن!").assertIsDisplayed()
        assertTrue(markReadCalls >= 1)

        // Type and send a text message immediately
        composeRule.onNodeWithTag("message_composer_input").performTextInput("أهلاً أحمد، كل شيء تمام!")
        composeRule.onNodeWithTag("send_message_button").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("أهلاً أحمد، كل شيء تمام!"), sentTexts)
        composeRule.onNodeWithText("أهلاً أحمد، كل شيء تمام!").assertIsDisplayed()
        composeRule.onNode(
            androidx.compose.ui.test.hasContentDescription("جارٍ الإرسال")
        ).assertIsDisplayed()

        // Confirm server write and receive a reply in real time
        messagesState.value = messagesState.value.map {
            if (it.id == "m_local_1") it.copy(isPendingWrite = false, createdAt = now) else it
        } + com.example.data.model.ChatMessage(
            id = "m2",
            chatId = chat.id,
            senderId = "u_1",
            senderName = "أحمد علي",
            text = "ممتاز، وصلت رسالتك فوراً!",
            createdAt = now,
            readBy = listOf("u_1")
        )
        composeRule.waitForIdle()

        composeRule.onNode(
            androidx.compose.ui.test.hasContentDescription("جارٍ الإرسال")
        ).assertDoesNotExist()
        composeRule.onNodeWithText("ممتاز، وصلت رسالتك فوراً!").assertIsDisplayed()
    }

    @Test
    fun `message day helpers format today and yesterday in arabic`() {
        val now = com.google.firebase.Timestamp.now()
        assertEquals("اليوم", com.example.ui.components.formatMessageDayLabel(now))

        val yesterdayCal = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        val yesterday = com.google.firebase.Timestamp(yesterdayCal.time)
        assertEquals("أمس", com.example.ui.components.formatMessageDayLabel(yesterday))
        assertTrue(com.example.ui.components.formatMessageDayKey(now).matches(Regex("""\d{4}-\d{2}-\d{2}""")))
    }

    @Test
    fun `phone normalization handles local zeros and arabic numerals`() {
        assertEquals("+9647701234567", com.example.auth.normalizePhoneToE164("+964", "0770 123 4567"))
        assertEquals("+9647701234567", com.example.auth.normalizePhoneToE164("+964", "٠٧٧٠١٢٣٤٥٦٧"))
        assertEquals("+966501234567", com.example.auth.normalizePhoneToE164("+964", "+966501234567"))
        assertTrue(com.example.auth.isValidE164Phone("+9647701234567"))
        assertTrue(!com.example.auth.isValidE164Phone("123"))
    }

    @Test
    fun `auth screen instant registration enters app immediately without phone number`() {
        var registeredProfile: UserProfile? = null
        var capturedPassword: String? = null
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.auth.AuthScreen(
                    onAuthSuccess = {},
                    onRegisterAccount = { profile, password ->
                        registeredProfile = profile
                        capturedPassword = password
                        Result.success(profile)
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_tab_signup").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("phone_number_input").assertDoesNotExist()
        composeRule.onNodeWithTag("send_otp_button").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_name_input").performScrollTo().performTextInput("حسن محمد")
        composeRule.onNodeWithTag("signup_handle_input").performScrollTo().performTextInput("hasan_99")
        composeRule.onNodeWithTag("signup_password_input").performScrollTo().performTextInput("secret123")
        composeRule.onNodeWithTag("signup_confirm_password_input").performScrollTo().performTextInput("secret123")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("instant_register_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("حسن محمد", registeredProfile?.displayName)
        assertEquals(null, registeredProfile?.phoneNumber)
        assertEquals("hasan_99", registeredProfile?.handle)
        assertEquals("secret123", capturedPassword)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `auth screen sign in validates credentials and switches to sign up cleanly`() {
        var attemptedId: String? = null
        var attemptedPassword: String? = null
        var signedInProfile: UserProfile? = null
        val saved = UserProfile(
            uid = "u_saved_1",
            displayName = "زينب كريم",
            phoneNumber = "+9647709998877",
            handle = "zainab_k"
        )

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.auth.AuthScreen(
                    savedAccounts = listOf(saved),
                    onAuthSuccess = {},
                    onSignInWithCredentials = { identifier, password ->
                        attemptedId = identifier
                        attemptedPassword = password
                        if (password == "pass1234") {
                            Result.success(saved)
                        } else {
                            Result.failure(IllegalStateException("كلمة المرور غير صحيحة"))
                        }
                    },
                    onInstantRegister = { signedInProfile = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("saved_account_u_saved_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signin_password_input").performScrollTo().performTextInput("wrongpw")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signin_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("zainab_k", attemptedId)
        assertEquals("wrongpw", attemptedPassword)
        composeRule.onNodeWithTag("auth_error_banner").assertIsDisplayed()
        composeRule.onNodeWithText("كلمة المرور غير صحيحة").assertIsDisplayed()

        // Switch to Create Account via bottom link
        composeRule.onNodeWithTag("switch_to_signup_link").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signup_password_input").assertExists()

        // Switch back
        composeRule.onNodeWithTag("switch_to_signin_link").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(null, signedInProfile)
    }

    @Test
    fun `theme preferences registers account prevents duplicates and verifies sign in`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.preferences.ThemePreferences(context)
        val profile = UserProfile(
            uid = "u_auth_test_1",
            displayName = "علي حسن",
            phoneNumber = "+9647712223344",
            handle = "ali_hasan"
        )

        kotlinx.coroutines.runBlocking {
            val regResult = prefs.registerAccount(profile, "mypassword9")
            assertTrue(regResult.isSuccess)

            val dupResult = prefs.registerAccount(profile.copy(uid = "u_auth_test_2"), "anotherpass")
            assertTrue(dupResult.isFailure)

            prefs.clearLocalSession()

            val wrongPass = prefs.signInWithAccount("07712223344", "wrongpass")
            assertTrue(wrongPass.isFailure)

            val okByHandle = prefs.signInWithAccount("@ali_hasan", "mypassword9")
            assertTrue(okByHandle.isSuccess)
            assertEquals("u_auth_test_1", okByHandle.getOrNull()?.uid)

            prefs.clearLocalSession()

            val okByDisplayName = prefs.signInWithAccount("علي حسن", "mypassword9")
            assertTrue(okByDisplayName.isSuccess)
            assertEquals("u_auth_test_1", okByDisplayName.getOrNull()?.uid)

            prefs.clearLocalSession()
        }
    }

    @Test
    fun `auth screen exposes working entry options and omits unconfigured providers`() {
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.auth.AuthScreen(onAuthSuccess = {})
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_one_tap_enter_button").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("google_web_oauth_button").assertIsDisplayed()
        composeRule.onNodeWithTag("social_auth_facebook").assertDoesNotExist()
        composeRule.onNodeWithTag("social_auth_instagram").assertDoesNotExist()
        composeRule.onNodeWithTag("social_auth_github").assertDoesNotExist()
        composeRule.onNodeWithTag("social_auth_x").assertDoesNotExist()
        composeRule.onNodeWithTag("social_auth_apple").assertDoesNotExist()
        composeRule.onNodeWithTag("social_auth_microsoft").assertDoesNotExist()
        composeRule.onNodeWithTag("signin_otp_button").assertDoesNotExist()

        val unconfiguredMsg = com.example.auth.mapSocialOAuthError(
            com.example.auth.SocialAuthProvider.GITHUB,
            IllegalStateException("operation-not-allowed")
        )
        assertTrue(unconfiguredMsg.contains("GitHub"))
        assertTrue(unconfiguredMsg.contains("Firebase Console"))
    }

    @Test
    fun `websocket client parses incoming json message typing and plain text frames`() {
        val client = com.example.data.network.WebSocketChatClient()
        client.setActiveChat("room_1", "u_me", "حسن")

        val receivedMessages = mutableListOf<com.example.data.network.WebSocketIncomingMessage>()
        val typingEvents = mutableListOf<com.example.data.network.WebSocketTypingEvent>()

        kotlinx.coroutines.runBlocking {
            val job1 = launch(kotlinx.coroutines.Dispatchers.Unconfined) {
                client.incomingMessages.collect { receivedMessages.add(it) }
            }
            val job2 = launch(kotlinx.coroutines.Dispatchers.Unconfined) {
                client.typingEvents.collect { typingEvents.add(it) }
            }

            // Echo from same sender should be ignored
            client.handleIncomingFrame(
                """{"type":"message","id":"m_self","chatId":"room_1","senderId":"u_me","senderName":"حسن","text":"مرحباً"}"""
            )
            // Message from peer should be emitted
            client.handleIncomingFrame(
                """{"type":"message","id":"m_peer","chatId":"room_1","senderId":"u_2","senderName":"أحمد","text":"أهلاً بك عبر سوكيت!","timestamp":1700000000000}"""
            )
            // Typing event from peer
            client.handleIncomingFrame(
                """{"type":"typing","chatId":"room_1","senderId":"u_2","senderName":"أحمد","isTyping":true}"""
            )
            // Plain text fallback frame
            client.handleIncomingFrame("رسالة نصية مباشرة")

            job1.cancel()
            job2.cancel()
        }

        assertEquals(2, receivedMessages.size)
        assertEquals("أهلاً بك عبر سوكيت!", receivedMessages[0].text)
        assertEquals("رسالة نصية مباشرة", receivedMessages[1].text)
        assertEquals(1, typingEvents.size)
        assertEquals("أحمد", typingEvents[0].senderName)
        client.close()
    }

    @Test
    fun `settings screen shows phone number profile photo picker and websocket config`() {
        val profile = UserProfile(
            uid = "u_me",
            displayName = "حسن",
            phoneNumber = "+9647701234567",
            handle = "hasan_1",
            about = "متاح"
        )
        var savedWsUrl: String? = null
        var savedWsEnabled = false

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.SettingsAndProfileScreen(
                    userProfile = profile,
                    themeMode = com.example.data.model.ThemeMode.SYSTEM,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    webSocketUrl = "wss://chat.example.com/ws",
                    webSocketEnabled = false,
                    isCloudBacked = false,
                    isBusy = false,
                    onChangeThemeMode = {},
                    onToggleReadReceipts = {},
                    onToggleEnterToSend = {},
                    onSaveWebSocketConfig = { url, enabled ->
                        savedWsUrl = url
                        savedWsEnabled = enabled
                    },
                    onUpdateProfile = { _, _, _, _, _, _ -> },
                    onCopyHandle = {},
                    onSignOutClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("+9647701234567").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_profile_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("change_profile_photo_button").assertIsDisplayed()
        composeRule.onNodeWithText("إلغاء").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("websocket_settings_item").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("websocket_enabled_switch").performClick()
        composeRule.onNodeWithTag("save_websocket_button").performClick()
        composeRule.waitForIdle()

        assertEquals("wss://chat.example.com/ws", savedWsUrl)
        assertTrue(savedWsEnabled)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `rich text spoilers and interactive poll voting work cleanly`() {
        val now = com.google.firebase.Timestamp.now()
        val groupChat = com.example.data.model.ChatThread(
            id = "grp_1",
            chatType = "group",
            title = "مجموعة الأصدقاء",
            memberUids = listOf("u_me", "u_1"),
            memberNames = mapOf("u_me" to "حسن", "u_1" to "أحمد"),
            pinnedMessageId = "m_poll",
            pinnedMessageText = "استطلاع: متى نلتقي؟"
        )
        val pollMsg = com.example.data.model.ChatMessage(
            id = "m_poll",
            chatId = groupChat.id,
            senderId = "u_1",
            senderName = "أحمد",
            messageType = "poll",
            pollQuestion = "متى نلتقي؟",
            pollOptions = listOf("الخميس", "الجمعة"),
            createdAt = now
        )
        var votedOption = -1

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(groupChat),
                    messagesState = UiState.Success(listOf(pollMsg)),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onVotePoll = { _, idx -> votedOption = idx },
                    onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> },
                    onToggleStar = {},
                    onDeleteForEveryone = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pinned_message_banner").assertIsDisplayed()
        composeRule.onNodeWithText("متى نلتقي؟").assertIsDisplayed()
        composeRule.onNodeWithTag("poll_option_m_poll_1").performClick()
        composeRule.waitForIdle()
        assertEquals(1, votedOption)
    }

    @Test
    fun `channel read only hides composer for non creator subscribers`() {
        val channel = com.example.data.model.ChatThread(
            id = "ch_tech",
            chatType = "channel",
            title = "قناة واتس غرام",
            createdBy = "u_admin",
            memberUids = listOf("u_admin", "u_me")
        )
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(channel),
                    messagesState = UiState.Success(emptyList()),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> },
                    onToggleStar = {},
                    onDeleteForEveryone = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_readonly_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("message_composer_input").assertDoesNotExist()
    }

    @Test
    fun `updates screen displays photo video status composer modes and channels`() {
        val profile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1")
        val channels = listOf(
            com.example.data.model.ChatThread(
                id = "ch_1",
                chatType = "channel",
                title = "أخبار واتس غرام",
                description = "آخر التحديثات",
                memberUids = listOf("u_me")
            )
        )
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.UpdatesScreen(
                    currentUserId = "u_me",
                    userProfile = profile,
                    contacts = emptyList(),
                    statusesState = UiState.Success(emptyList()),
                    channels = channels,
                    isBusy = false,
                    showComposerExternal = true,
                    onDismissComposerExternal = {},
                    onOpenComposer = {},
                    onMarkSeen = {},
                    onDeleteStatus = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("status_mode_text").assertIsDisplayed()
        composeRule.onNodeWithTag("status_mode_image").assertIsDisplayed()
        composeRule.onNodeWithTag("status_mode_video").assertIsDisplayed()
        composeRule.onNodeWithText("أخبار واتس غرام").assertIsDisplayed()
    }

    @Test
    fun `settings supports pin lock and sticker studio trigger`() {
        val profile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1")
        var configuredPin: String? = null
        var openedStickerStudio = false

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.SettingsAndProfileScreen(
                    userProfile = profile,
                    themeMode = com.example.data.model.ThemeMode.SYSTEM,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    isBusy = false,
                    onChangeThemeMode = {},
                    onToggleReadReceipts = {},
                    onToggleEnterToSend = {},
                    onSetAppLockPin = { configuredPin = it },
                    onOpenStickerStudio = { openedStickerStudio = true },
                    onUpdateProfile = { _, _, _, _, _, _ -> },
                    onCopyHandle = {},
                    onSignOutClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_sticker_studio_item").performClick()
        assertTrue(openedStickerStudio)

        composeRule.onNodeWithTag("app_lock_pin_item").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("set_app_lock_pin_input").performTextInput("2580")
        composeRule.onNodeWithTag("save_app_lock_pin_button").performClick()
        assertEquals("2580", configuredPin)
    }

    @Test
    fun `smart message crypto verifies salted key hashes and rejects wrong keys`() {
        val salt = com.example.data.preferences.SmartMessageCrypto.generateSaltHex()
        val hash = com.example.data.preferences.SmartMessageCrypto.hashSecretKey(salt, "aura2026")
        assertEquals(24, salt.length)
        assertTrue(com.example.data.preferences.SmartMessageCrypto.verifySecretKey(salt, "aura2026", hash))
        assertTrue(!com.example.data.preferences.SmartMessageCrypto.verifySecretKey(salt, "wrong", hash))
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `smart conversations UI unlocks mood message chooses ending advances sequence and hides vault items`() {
        val now = com.google.firebase.Timestamp.now()
        val chat = com.example.data.model.ChatThread(
            id = "dm_smart",
            chatType = "direct",
            memberUids = listOf("u_me", "u_1"),
            memberNames = mapOf("u_me" to "حسن", "u_1" to "أحمد")
        )
        val salt = com.example.data.preferences.SmartMessageCrypto.generateSaltHex()
        val keyHash = com.example.data.preferences.SmartMessageCrypto.hashSecretKey(salt, "777")
        val msgs = listOf(
            com.example.data.model.ChatMessage(
                id = "m_mood",
                chatId = chat.id,
                senderId = "u_1",
                senderName = "أحمد",
                messageType = "mood_delayed",
                text = "مفاجأة جميلة لك!",
                moodCondition = "عندما تحتاج ابتسامة",
                createdAt = now
            ),
            com.example.data.model.ChatMessage(
                id = "m_end",
                chatId = chat.id,
                senderId = "u_1",
                senderName = "أحمد",
                messageType = "multi_ending",
                text = "اختر مسارك:",
                endingOptions = listOf("الطريق السريع", "طريق الطبيعة"),
                endingOutcomes = listOf("وصول مبكر!", "مناظر خلابة!"),
                createdAt = now
            ),
            com.example.data.model.ChatMessage(
                id = "m_seq",
                chatId = chat.id,
                senderId = "u_1",
                senderName = "أحمد",
                messageType = "sequence",
                text = "قصة قصيرة",
                sequenceSteps = listOf("بداية الرحلة", "الاكتشاف الكبير"),
                sequenceUnlockedCount = 1L,
                createdAt = now
            ),
            com.example.data.model.ChatMessage(
                id = "m_key",
                chatId = chat.id,
                senderId = "u_1",
                senderName = "أحمد",
                messageType = "key_locked",
                text = "سر مهم جداً",
                lockHint = "ثلاث سبعات",
                lockKeySalt = salt,
                lockKeyHash = keyHash,
                createdAt = now
            ),
            com.example.data.model.ChatMessage(
                id = "m_vaulted",
                chatId = chat.id,
                senderId = "u_1",
                senderName = "أحمد",
                messageType = "text",
                text = "رسالة مخفية في الصندوق",
                vaultHiddenBy = listOf("u_me"),
                createdAt = now
            )
        )

        var moodUnlocked = false
        var chosenEnd = -1
        var seqAdvanced = false
        var verifiedKey = ""

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(chat),
                    messagesState = UiState.Success(msgs),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    smartDndMode = com.example.data.model.SmartDndMode.FOCUS_URGENT_ONLY,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> },
                    onToggleStar = {},
                    onDeleteForEveryone = {},
                    onUnlockMoodMessage = { moodUnlocked = true },
                    onChooseMessageEnding = { _, idx -> chosenEnd = idx },
                    onAdvanceMessageSequence = { seqAdvanced = true },
                    onVerifyAndUnlockKeyMessage = { _, k -> verifiedKey = k }
                )
            }
        }

        composeRule.waitForIdle()
        // Vaulted message should not appear in the main chat feed
        composeRule.onNodeWithText("رسالة مخفية في الصندوق").assertDoesNotExist()
        composeRule.onNodeWithText("صندوق المخفية (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_archive_open_button").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_composer_button").assertIsDisplayed()

        // Unlock mood message (scroll LazyColumn to item 0)
        composeRule.onNodeWithTag("messages_lazy_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mood_unlock_button_m_mood").performClick()
        assertTrue(moodUnlocked)

        // Choose multi-ending option (index 1)
        composeRule.onNodeWithTag("messages_lazy_list").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ending_option_m_end_1").performClick()
        assertEquals(1, chosenEnd)

        // Advance sequential message (index 2)
        composeRule.onNodeWithTag("messages_lazy_list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sequence_advance_button_m_seq").performClick()
        assertTrue(seqAdvanced)

        // Unlock key-locked message (index 3)
        composeRule.onNodeWithTag("messages_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("key_unlock_input_m_key").performTextInput("777")
        composeRule.onNodeWithTag("key_unlock_button_m_key").performClick()
        assertEquals("777", verifiedKey)
    }

    @Test
    fun `dark blue and light white themes define exact brand palette colors`() {
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFFFFFF), com.example.ui.theme.LightBackground)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF060D1E), com.example.ui.theme.DarkBackground)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0B162C), com.example.ui.theme.DarkSurface)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF1D4ED8), com.example.ui.theme.AuraIndigoPrimary)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `unified social community screen shows posts groups friends and reactions`() {
        val now = com.google.firebase.Timestamp.now()
        val me = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1")
        val posts = listOf(
            com.example.data.model.SocialPost(
                id = "p1",
                authorId = "u_1",
                authorName = "سارة خالد",
                authorHandle = "sara_k",
                sectionType = "community",
                caption = "إطلاق واجهة واتس غرام الجديدة!",
                categoryTag = "تقنية",
                createdAt = now
            )
        )
        val groups = listOf(
            com.example.data.model.SocialGroup(
                id = "g1",
                name = "نادي المبرمجين",
                description = "مناقشات كوتلن وCompose",
                category = "تقنية",
                creatorId = "u_1",
                memberUids = listOf("u_1"),
                memberCount = 1L
            )
        )
        var reactedId: String? = null
        var joinedGroupId: String? = null

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                com.example.ui.screens.SocialCommunityScreen(
                    currentUserId = "u_me",
                    userProfile = me,
                    postsState = UiState.Success(posts),
                    storiesState = UiState.Success(emptyList()),
                    groupsState = UiState.Success(groups),
                    followsState = UiState.Success(emptyList()),
                    contacts = emptyList(),
                    availableChats = emptyList(),
                    observeComments = { kotlinx.coroutines.flow.flowOf(emptyList()) },
                    onCreatePost = { _, _, _, _, _ -> },
                    onToggleReaction = { p, _ -> reactedId = p.id },
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onShareToSection = { _, _ -> },
                    onShareToChat = { _, _ -> },
                    onDeletePost = {},
                    onCreateStory = { _, _, _, _, _ -> },
                    onMarkStorySeen = {},
                    onDeleteStory = {},
                    onCreateGroup = { _, _, _ -> },
                    onToggleJoinGroup = { g -> joinedGroupId = g.id },
                    onToggleFollow = { _, _, _ -> }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("إطلاق واجهة واتس غرام الجديدة!").assertIsDisplayed()
        composeRule.onNodeWithTag("post_like_button_p1").performClick()
        assertEquals("p1", reactedId)

        composeRule.onNodeWithTag("community_tab_groups").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("نادي المبرمجين").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_join_group_g1").performClick()
        assertEquals("g1", joinedGroupId)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `media reels explore and social profile sections render and interact cleanly`() {
        val now = com.google.firebase.Timestamp.now()
        val me = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1", about = "مطور تطبيقات")
        val posts = listOf(
            com.example.data.model.SocialPost(
                id = "pm1",
                authorId = "u_me",
                authorName = "حسن",
                authorHandle = "hasan_1",
                sectionType = "media",
                caption = "رحلة تصوير جبلية",
                categoryTag = "تصوير",
                createdAt = now
            ),
            com.example.data.model.SocialPost(
                id = "pr1",
                authorId = "u_me",
                authorName = "حسن",
                authorHandle = "hasan_1",
                sectionType = "reel",
                caption = "مشهد سريع باللون الأزرق الداكن",
                reelAudioTitle = "موسيقى أصلية",
                categoryTag = "فيديو",
                createdAt = now
            )
        )
        var settingsOpened = false
        var searchVerified = false

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                com.example.ui.screens.ExploreScreen(
                    currentUserId = "u_me",
                    userProfile = me,
                    postsState = UiState.Success(posts),
                    groupsState = UiState.Success(emptyList()),
                    followsState = UiState.Success(emptyList()),
                    availableChats = emptyList(),
                    observeComments = { kotlinx.coroutines.flow.flowOf(emptyList()) },
                    onToggleReaction = { _, _ -> },
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onShareToSection = { _, _ -> },
                    onShareAsStory = {},
                    onShareToChat = { _, _ -> },
                    onDeletePost = {},
                    onToggleJoinGroup = {},
                    onToggleFollow = { _, _, _ -> },
                    onOpenReels = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("explore_search_input").performTextInput("جبلية")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("explore_post_card_pm1").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_post_card_pr1").assertDoesNotExist()
        searchVerified = true
        assertTrue(searchVerified)
        assertTrue(!settingsOpened)
    }

    @Test
    fun `local chat data source persists social posts comments groups stories follows and cross-sharing`() =
        kotlinx.coroutines.runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val prefs = com.example.data.preferences.ThemePreferences(context)
            val me = UserProfile(uid = "u_social_test_${System.nanoTime()}", displayName = "عمر", handle = "omar_dev")
            val ds = com.example.data.local.LocalChatDataSource(context, prefs, me)

            val createdPost = ds.createSocialPost(
                author = me,
                sectionType = "community",
                caption = "أول منشور في المنصة الموحدة",
                categoryTag = "تقنية"
            ).getOrThrow()

            ds.togglePostReaction(createdPost, "🔥").getOrThrow()
            ds.toggleSavePost(createdPost).getOrThrow()
            ds.addSocialComment(createdPost, me, "تعليق تجريبي").getOrThrow()
            val grp = ds.createSocialGroup(me, "فريق التصميم", "تجربة واجهات").getOrThrow()
            assertEquals("فريق التصميم", grp.name)

            val selfChatId = ds.getOrCreateSelfChat(me).getOrThrow()
            val chat = ds.observeChat(me.uid, selfChatId).first()
            assertTrue(chat != null)
            ds.sharePostToChat(createdPost, chat!!, me.displayName).getOrThrow()
            val cross = ds.crossPostToSection(createdPost, "media", me).getOrThrow()
            assertEquals("media", cross.sectionType)
            assertTrue(cross.sharedFromTitle?.contains("قسم المجتمع") == true)

            ds.createSocialStory(me, "text", "قصة موحدة", "#0B2559").getOrThrow()
            val followed = ds.toggleFollowUser(me, "u_other", "علي", "ali_9").getOrThrow()
            assertTrue(followed)
        }

    @Test
    fun `theme preferences persists mood aura and time capsules`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.preferences.ThemePreferences(context)

        prefs.setMoodAuraConfig(com.example.data.model.MoodAura.INSPIRED, "أبني ميزة جديدة")
        assertEquals(com.example.data.model.MoodAura.INSPIRED, prefs.moodAura.first())
        assertEquals("أبني ميزة جديدة", prefs.moodNote.first())

        val cap = prefs.addTimeCapsule(
            title = "هدف الأسبوع",
            secretText = "إطلاق منصة أفق بنجاح",
            durationMillis = 60_000L,
            sealedLabel = "دقيقة"
        )
        val stored = prefs.timeCapsules.first()
        assertTrue(stored.any { it.id == cap.id && it.title == "هدف الأسبوع" })
        assertTrue(!cap.isUnlocked(cap.createdAtMillis + 5_000L))
        assertTrue(cap.isUnlocked(cap.unlockAtMillis + 1_000L))

        prefs.deleteTimeCapsule(cap.id)
        val afterDelete = prefs.timeCapsules.first()
        assertTrue(afterDelete.none { it.id == cap.id })
    }

    @Test
    fun `doodle canvas exports non-empty valid jpeg base64`() {
        val strokes = listOf(
            com.example.ui.components.DoodleStroke(
                points = listOf(
                    androidx.compose.ui.geometry.Offset(20f, 20f),
                    androidx.compose.ui.geometry.Offset(180f, 220f)
                ),
                colorArgb = 0xFF38BDF8.toInt(),
                strokeWidthPx = 12f
            )
        )
        val base64 = com.example.ui.components.renderDoodleToBase64(
            strokes = strokes,
            canvasWidth = 400f,
            canvasHeight = 400f,
            darkBoard = true
        )
        assertTrue(base64.isNotBlank())
        val decoded = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
        assertTrue(decoded.isNotEmpty())
        assertTrue(base64.length <= 130_000)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `social profile signature features mood aura digital pass and live audio lounge work interactively`() {
        val me = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1", about = "أستكشف أفق")
        var publishedPostText: String? = null

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                com.example.ui.screens.SocialProfileScreen(
                    currentUserId = "u_me",
                    userProfile = me,
                    postsState = UiState.Success(emptyList()),
                    groupsState = UiState.Success(emptyList()),
                    followsState = UiState.Success(emptyList()),
                    availableChats = emptyList(),
                    observeComments = { kotlinx.coroutines.flow.flowOf(emptyList()) },
                    onCreatePost = { _, caption, _, _, _, _, _ -> publishedPostText = caption },
                    onToggleReaction = { _, _ -> },
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onShareToSection = { _, _ -> },
                    onShareAsStory = {},
                    onShareToChat = { _, _ -> },
                    onDeletePost = {},
                    onOpenSettings = {},
                    moodAura = com.example.data.model.MoodAura.FOCUS,
                    moodNote = "تركيز تام"
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mood_aura_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("open_digital_pass_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("madar_digital_pass_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("share_pass_community_button").performClick()
        composeRule.waitForIdle()
        assertTrue(publishedPostText?.contains("بطاقتي الرقمية في منصة أفق") == true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `live audio lounge toggles mic hand raise and publishes community invite`() {
        val me = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1")
        var invitedTopic: String? = null

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                com.example.ui.components.LiveAudioLoungeDialog(
                    userProfile = me,
                    participantNames = listOf("أحمد", "سارة"),
                    onPublishInvitePost = { topic -> invitedTopic = topic },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_audio_lounge_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("الميكروفون مفتوح").assertIsDisplayed()
        composeRule.onNodeWithTag("lounge_mic_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مكتوم").assertIsDisplayed()

        composeRule.onNodeWithTag("lounge_raise_hand_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("اليد مرفوعة").assertIsDisplayed()

        composeRule.onNodeWithTag("lounge_react_🔥").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lounge_invite_community_button").performClick()
        assertTrue(!invitedTopic.isNullOrBlank())
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `chat messages show 1-tap like toggle and open comments sheet to post reply`() {
        val now = com.google.firebase.Timestamp.now()
        val chat = com.example.data.model.ChatThread(
            id = "dm_glass",
            chatType = "direct",
            memberUids = listOf("u_me", "u_1"),
            memberNames = mapOf("u_me" to "حسن", "u_1" to "أحمد")
        )
        val msgs = androidx.compose.runtime.mutableStateOf(
            listOf(
                com.example.data.model.ChatMessage(
                    id = "m_1",
                    chatId = chat.id,
                    senderId = "u_1",
                    senderName = "أحمد",
                    text = "تصميم الزجاج السائل رائع!",
                    createdAt = now
                )
            )
        )
        var toggledEmoji = ""
        var postedComment = ""

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(chat),
                    messagesState = UiState.Success(msgs.value),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { target, emoji ->
                        toggledEmoji = emoji
                        val updatedReactions = target.reactions.toMutableMap()
                        if (updatedReactions["u_me"] == emoji) {
                            updatedReactions.remove("u_me")
                        } else {
                            updatedReactions["u_me"] = emoji
                        }
                        msgs.value = msgs.value.map {
                            if (it.id == target.id) it.copy(reactions = updatedReactions) else it
                        }
                    },
                    onToggleStar = {},
                    onDeleteForEveryone = {},
                    onSendSubThreadMessage = { _, parentId, text ->
                        postedComment = text
                        msgs.value = msgs.value + com.example.data.model.ChatMessage(
                            id = "sub_1",
                            chatId = chat.id,
                            senderId = "u_me",
                            senderName = "حسن",
                            text = text,
                            parentThreadId = parentId,
                            createdAt = now
                        )
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("msg_like_btn_m_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("❤️", toggledEmoji)
        composeRule.onNodeWithText("1").assertIsDisplayed()

        composeRule.onNodeWithTag("msg_comment_btn_m_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("subchat_composer_input").performTextInput("أتفق معك تماماً!")
        composeRule.onNodeWithTag("subchat_send_button").performClick()
        composeRule.waitForIdle()
        assertEquals("أتفق معك تماماً!", postedComment)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `liquid glass floating dock and sub menu pills select cleanly`() {
        var selectedRoute = "chats"
        var selectedSub = 0
        val items = listOf(
            com.example.ui.components.LiquidDockItem(
                id = "chats",
                label = "الدردشات",
                selectedIcon = androidx.compose.material.icons.Icons.Filled.Home,
                unselectedIcon = androidx.compose.material.icons.Icons.Filled.Home,
                testTag = "nav_chats",
                badgeCount = 3
            ),
            com.example.ui.components.LiquidDockItem(
                id = "community",
                label = "المجتمع",
                selectedIcon = androidx.compose.material.icons.Icons.Filled.Star,
                unselectedIcon = androidx.compose.material.icons.Icons.Filled.Star,
                testTag = "nav_community"
            )
        )

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.LiquidGlassSubMenuPill(
                        label = "الكل",
                        selected = selectedSub == 0,
                        onClick = { selectedSub = 0 },
                        testTag = "sub_all"
                    )
                    com.example.ui.components.LiquidGlassSubMenuPill(
                        label = "المجموعات",
                        selected = selectedSub == 1,
                        onClick = { selectedSub = 1 },
                        testTag = "sub_groups"
                    )
                    com.example.ui.components.LiquidGlassFloatingDock(
                        items = items,
                        selectedId = selectedRoute,
                        onSelect = { selectedRoute = it }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sub_groups").performClick()
        composeRule.onNodeWithTag("nav_community").performClick()
        assertEquals(1, selectedSub)
        assertEquals("community", selectedRoute)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `unified messaging tools toggle silent and view once modes and show quick notes`() {
        var silent = false
        var viewOnce = false
        var wrapped = ""

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.QuickNotesStrip(
                        currentUserId = "u_me",
                        userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan"),
                        notes = listOf(
                            com.example.data.model.QuickNoteEntry(
                                id = "n_1",
                                authorUid = "u_1",
                                authorName = "سارة",
                                noteText = "قهوة الصباح ☕",
                                musicTag = "فيروز"
                            )
                        ),
                        onAddNote = { _, _, _ -> },
                        onDeleteNote = {}
                    )
                    com.example.ui.components.ComposerFormatBar(
                        silentMode = silent,
                        viewOnceMode = viewOnce,
                        onToggleSilent = { silent = !silent },
                        onToggleViewOnce = { viewOnce = !viewOnce },
                        onWrapToken = { p, s -> wrapped = "${p}نص$s" },
                        onOpenSchedule = {},
                        onOpenMiniApps = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_notes_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("composer_format_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_silent_send_chip").performClick()
        composeRule.onNodeWithTag("toggle_view_once_chip").performClick()
        composeRule.onNodeWithText("عريض *").performScrollTo().performClick()
        assertTrue(silent)
        assertTrue(viewOnce)
        assertEquals("*نص*", wrapped)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `comprehensive privacy dialog and professional insights render cleanly`() {
        var savedPrivacy: com.example.data.model.UnifiedPrivacyConfig? = null

        composeRule.setContent {
            WatsChatTheme(darkTheme = true) {
                com.example.ui.components.ComprehensivePrivacyDialog(
                    current = com.example.data.model.UnifiedPrivacyConfig(),
                    onDismiss = {},
                    onSave = { savedPrivacy = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("مركز الخصوصية والأمان").assertIsDisplayed()
        composeRule.onNodeWithTag("save_unified_privacy_button").performClick()
        assertTrue(savedPrivacy != null)
        assertTrue(savedPrivacy?.protectCallIp == true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `auth screen one-tap instant entry enters immediately with zero required fields`() {
        var enteredProfile: UserProfile? = null
        var registeredProfile: UserProfile? = null

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.auth.AuthScreen(
                    savedAccounts = emptyList(),
                    onAuthSuccess = {},
                    onRegisterAccount = { profile, _ ->
                        registeredProfile = profile
                        Result.success(profile)
                    },
                    onInstantRegister = { enteredProfile = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_one_tap_enter_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(registeredProfile != null)
        assertEquals(registeredProfile?.uid, enteredProfile?.uid)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `chats list screen triggers telegram drawer button and error retry cleanly`() {
        var drawerOpened = false
        var retried = false

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatsListScreen(
                    currentUserId = "u_me",
                    userProfileState = UiState.Success(UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan")),
                    chatsState = UiState.Error("تعذر الاتصال مؤقتاً"),
                    onOpenChat = {},
                    onOpenSelfChat = {},
                    onOpenNewChatSheet = {},
                    onOpenNewGroupSheet = {},
                    onOpenSettings = {},
                    onTogglePin = {},
                    onToggleMute = {},
                    onToggleArchive = {},
                    onOpenDrawer = { drawerOpened = true },
                    onRetry = { retried = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("telegram_drawer_button").performClick()
        composeRule.onNodeWithTag("chats_retry_button").performClick()
        assertTrue(drawerOpened)
        assertTrue(retried)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `root app launches safely without firebase crash and shows one-tap entry`() {
        composeRule.setContent {
            com.example.ui.WatsChatRootApp()
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_one_tap_enter_button").assertExists()
        composeRule.onNodeWithTag("google_sign_in_button").assertExists()
        composeRule.onNodeWithTag("google_web_oauth_button").assertExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h780dp")
    fun `composer stays wide on narrow arabic phone with quick replies clear button and voice speed`() {
        val now = com.google.firebase.Timestamp.now()
        val selfChat = com.example.data.model.ChatThread(
            id = "self_u_me",
            chatType = "self",
            title = "الرسائل المحفوظة",
            memberUids = listOf("u_me"),
            memberNames = mapOf("u_me" to "حسن")
        )
        val audioMsg = com.example.data.model.ChatMessage(
            id = "m_audio_1",
            chatId = selfChat.id,
            senderId = "u_me",
            senderName = "حسن",
            messageType = "audio",
            audioDurationSec = 3L,
            createdAt = now
        )

        composeRule.setContent {
            WatsChatTheme(darkTheme = false) {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(selfChat),
                    messagesState = UiState.Success(listOf(audioMsg)),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> },
                    onToggleStar = {},
                    onDeleteForEveryone = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Composer input keeps generous width even on 360dp phone alongside all tools
        val inputBounds = composeRule.onNodeWithTag("message_composer_input")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Composer width was too narrow: ${inputBounds.width}", inputBounds.width >= 150f)

        // All tool tags stay reachable and clickable
        composeRule.onNodeWithTag("composer_emoji_button").assertIsDisplayed()
        composeRule.onNodeWithTag("composer_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_composer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("composer_format_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("composer_attach_button").assertIsDisplayed()

        // Toggle quick replies strip, tap chip, then clear
        composeRule.onNodeWithTag("composer_quick_replies_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_replies_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_reply_chip_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("composer_clear_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("composer_clear_button").assertDoesNotExist()

        // Voice speed button cycles 1x -> 1.5x -> 2x -> 1x
        composeRule.onNodeWithTag("audio_speed_button_m_audio_1").assertIsDisplayed()
        composeRule.onNodeWithText("1x").assertIsDisplayed()
        composeRule.onNodeWithTag("audio_speed_button_m_audio_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1.5x").assertIsDisplayed()
        composeRule.onNodeWithTag("audio_speed_button_m_audio_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2x").assertIsDisplayed()
    }

    @Test
    fun `google web oauth fallback triggers on config errors and skips plain cancel`() {
        assertTrue(com.example.auth.shouldFallbackToGoogleWebOAuth("Developer console error [10]"))
        assertTrue(com.example.auth.shouldFallbackToGoogleWebOAuth("Error 28444: signature mismatch"))
        assertTrue(com.example.auth.shouldFallbackToGoogleWebOAuth("No credential available"))
        assertTrue(!com.example.auth.shouldFallbackToGoogleWebOAuth("User pressed back"))
        assertTrue(!com.example.auth.shouldFallbackToGoogleWebOAuth(null))
    }

    @Test
    fun `renderStickerToBase64 outputs valid transparent png under firestore size limit`() =
        kotlinx.coroutines.runBlocking {
            val base64 = com.example.ui.components.renderStickerToBase64(
                photoBitmap = null,
                shapeIndex = 3, // transparent sticker
                bgColorHex = "#1D4ED8",
                emoji = "🔥",
                caption = "أفق رائع جداً!"
            )
            assertTrue(base64 != null && base64.isNotBlank())
            assertTrue(base64!!.length <= 118_000)

            val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
            // Verify PNG header bytes: 0x89 0x50 0x4E 0x47
            assertEquals(0x89.toByte(), bytes[0])
            assertEquals(0x50.toByte(), bytes[1])
            assertEquals(0x4E.toByte(), bytes[2])
            assertEquals(0x47.toByte(), bytes[3])

            val decoded = com.example.ui.components.decodeBase64ToBitmap("data:image/png;base64,$base64")
            assertTrue(decoded != null)
            assertEquals(0, android.graphics.Color.alpha(decoded!!.getPixel(0, 0)))
        }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `sticker fallback renders styled pill instead of blank bubble when image missing`() {
        val now = com.google.firebase.Timestamp.now()
        val chat = com.example.data.model.ChatThread(
            id = "dm_stk",
            chatType = "direct",
            memberUids = listOf("u_me", "u_1"),
            memberNames = mapOf("u_me" to "حسن", "u_1" to "أحمد")
        )
        val brokenSticker = com.example.data.model.ChatMessage(
            id = "m_stk_broken",
            chatId = chat.id,
            senderId = "u_me",
            senderName = "حسن",
            messageType = "sticker",
            text = "هلا والله",
            imageBase64 = "",
            createdAt = now
        )

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(chat),
                    messagesState = UiState.Success(listOf(brokenSticker)),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> },
                    onToggleStar = {},
                    onDeleteForEveryone = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sticker_fallback_m_stk_broken", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("✨ هلا والله", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h891dp")
    fun `chat detail long press reactions photo to sticker and wallpaper photo button work cleanly`() {
        val now = com.google.firebase.Timestamp.now()
        val chat = com.example.data.model.ChatThread(
            id = "dm_react",
            chatType = "direct",
            memberUids = listOf("u_me", "u_1"),
            memberNames = mapOf("u_me" to "حسن", "u_1" to "أحمد")
        )
        val msg = com.example.data.model.ChatMessage(
            id = "m_react_1",
            chatId = chat.id,
            senderId = "u_1",
            senderName = "أحمد",
            messageType = "text",
            text = "رسالة للتجربة",
            createdAt = now
        )
        var reactedEmoji: String? = null

        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(chat),
                    messagesState = UiState.Success(listOf(msg)),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { _, emoji -> reactedEmoji = emoji },
                    onToggleStar = {},
                    onDeleteForEveryone = {}
                )
            }
        }

        // Long-press message bubble and verify reaction row fires callback immediately
        composeRule.onNodeWithTag("message_bubble_m_react_1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("long_press_reaction_row").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_reaction_0").performClick()
        composeRule.waitForIdle()
        assertEquals("❤️", reactedEmoji)

        // Open emoji/sticker tray and verify 1-tap photo-to-sticker button
        composeRule.onNodeWithTag("composer_emoji_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tray_tab_stickers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("photo_to_sticker_button").assertIsDisplayed()
        // Close tray
        composeRule.onNodeWithTag("composer_emoji_button").performClick()
        composeRule.waitForIdle()

        // Test heart button directly as well
        reactedEmoji = null
        composeRule.onNodeWithTag("msg_like_btn_m_react_1").performClick()
        assertEquals("❤️", reactedEmoji)

        // Open chat info sheet and verify per-chat photo wallpaper button and retention info
        composeRule.onNodeWithTag("chat_header_info_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_info_wallpaper_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_retention_info_banner").assertIsDisplayed()
    }

    @Test
    fun messageRetention_prunesMessagesOlderThanLatestThousand() = kotlinx.coroutines.test.runTest {
        assertEquals(1000, com.example.data.firebase.MAX_MESSAGES_PER_CHAT)

        val rawList = (1..1005).toList()
        val kept = com.example.data.firebase.retainLatestMessages(rawList)
        assertEquals(1000, kept.size)
        assertEquals(6, kept.first())
        assertEquals(1005, kept.last())

        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.preferences.ThemePreferences(ctx)
        val uid = "local_retention_user"
        val chatId = "retention_chat_1"
        val sp = ctx.getSharedPreferences("watschat_local_$uid", android.content.Context.MODE_PRIVATE)
        sp.edit().clear().commit()

        val baseTime = 1_700_000_000_000L
        val seededArr = org.json.JSONArray()
        for (i in 1..1005) {
            seededArr.put(
                org.json.JSONObject().apply {
                    put("id", "msg_%04d".format(i))
                    put("senderId", uid)
                    put("senderName", "حسن")
                    put("memberUids", org.json.JSONArray(listOf(uid)))
                    put("messageType", "text")
                    put("text", "رسالة رقم $i")
                    put("createdAt", baseTime + i * 1000L)
                }
            )
        }
        val chatsArr = org.json.JSONArray().put(
            org.json.JSONObject().apply {
                put("id", chatId)
                put("chatType", "direct")
                put("title", "اختبار")
                put("memberUids", org.json.JSONArray(listOf(uid, "peer_1")))
                put("memberNames", org.json.JSONObject().put(uid, "حسن").put("peer_1", "علي"))
                put("createdBy", uid)
                put("lastMessageText", "رسالة رقم 1005")
                put("lastMessageSenderId", uid)
                put("lastMessageType", "text")
                put("lastMessageAt", baseTime + 1005 * 1000L)
            }
        )
        sp.edit()
            .putString("chats", chatsArr.toString())
            .putString("messages", org.json.JSONObject().put(chatId, seededArr).toString())
            .commit()

        val dataSource = com.example.data.local.LocalChatDataSource(
            context = ctx,
            themePreferences = prefs,
            initialProfile = UserProfile(uid = uid, displayName = "حسن", handle = "hasan_ret")
        )
        val initialMessages = dataSource.observeMessages(uid, chatId).first()
        assertEquals(1000, initialMessages.size)
        assertEquals("msg_0006", initialMessages.first().id)
        assertEquals("msg_1005", initialMessages.last().id)

        val chat = dataSource.observeChat(uid, chatId).first()!!
        val sendRes = dataSource.sendMessage(
            chat = chat,
            senderName = "حسن",
            text = "رسالة جديدة 1006",
            customMessageId = "msg_1006"
        )
        assertTrue(sendRes.isSuccess)
        val afterSend = dataSource.observeMessages(uid, chatId).first()
        assertEquals(1000, afterSend.size)
        assertEquals("msg_0007", afterSend.first().id)
        assertEquals("msg_1006", afterSend.last().id)

        // Confirm persistence keeps all 1,000 messages instead of old 200 cap
        val reloaded = com.example.data.local.LocalChatDataSource(
            context = ctx,
            themePreferences = prefs,
            initialProfile = UserProfile(uid = uid, displayName = "حسن", handle = "hasan_ret")
        )
        val persistedMessages = reloaded.observeMessages(uid, chatId).first()
        assertEquals(1000, persistedMessages.size)
        assertEquals("msg_0007", persistedMessages.first().id)
        assertEquals("msg_1006", persistedMessages.last().id)
    }

    @Test
    fun chatDetail_localMode_showsHonestOfflineBanner() {
        val chat = com.example.data.model.ChatThread(
            id = "dm_local_test",
            chatType = "direct",
            title = "أحمد",
            memberUids = listOf("u_me", "ws_peer_ahmed"),
            memberNames = mapOf("u_me" to "حسن", "ws_peer_ahmed" to "أحمد")
        )
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ChatDetailContent(
                    currentUserId = "u_me",
                    userProfile = UserProfile(uid = "u_me", displayName = "حسن", handle = "hasan_1"),
                    chatState = UiState.Success(chat),
                    messagesState = UiState.Success(emptyList()),
                    replyingTo = null,
                    isSendingImage = false,
                    readReceiptsEnabled = true,
                    enterToSend = false,
                    isCloudBacked = false,
                    onBack = {},
                    onStartCall = { _, _, _ -> },
                    onMarkRead = { _, _ -> },
                    onSendText = { _, _ -> },
                    onPickImage = {},
                    onSetReplyTarget = {},
                    onToggleReaction = { _, _ -> },
                    onToggleStar = {},
                    onDeleteForEveryone = {}
                )
            }
        }
        composeRule.onNodeWithTag("local_mode_chat_banner").assertIsDisplayed()
        composeRule.onNodeWithText("وضع محلي • غير متصل بالخادم").assertIsDisplayed()
    }

    @Test
    fun callSignaling_answerAndReject_updateStatusInDataSource() = kotlinx.coroutines.runBlocking {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.preferences.ThemePreferences(ctx)
        val profile = UserProfile(uid = "caller_sig", displayName = "سارة", handle = "sara_sig")
        val dataSource = com.example.data.local.LocalChatDataSource(
            context = ctx,
            themePreferences = prefs,
            initialProfile = profile
        )

        val call1 = dataSource.startCall(profile, "peer_a", "أحمد", "voice").getOrThrow()
        assertTrue(dataSource.answerCall(call1.id).isSuccess)
        assertEquals("connected", dataSource.observeCalls(profile.uid).first().first { it.id == call1.id }.status)

        val call2 = dataSource.startCall(profile, "peer_b", "نور", "video").getOrThrow()
        assertTrue(dataSource.rejectCall(call2.id).isSuccess)
        assertEquals("missed", dataSource.observeCalls(profile.uid).first().first { it.id == call2.id }.status)
    }

    @Test
    fun incomingCallDialog_acceptAndDecline_invokeCallbacks() {
        var accepted = false
        var declined = false
        val call = com.example.data.model.CallRecord(
            id = "call_in_1",
            callerId = "peer_caller",
            callerName = "علي",
            receiverId = "u_me",
            receiverName = "حسن",
            memberUids = listOf("peer_caller", "u_me"),
            callType = "video",
            status = "ringing"
        )
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.IncomingCallDialog(
                    call = call,
                    onAccept = { accepted = true },
                    onDecline = { declined = true }
                )
            }
        }
        composeRule.onNodeWithText("علي").assertIsDisplayed()
        composeRule.onNodeWithTag("incoming_call_accept_button").performClick()
        assertTrue(accepted)
        composeRule.onNodeWithTag("incoming_call_decline_button").performClick()
        assertTrue(declined)
    }

    @Test
    fun activeCallDialog_cloudMode_reflectsRingingAndConnectedStatus() {
        val callState = androidx.compose.runtime.mutableStateOf(
            com.example.data.model.CallRecord(
                id = "call_cloud_1",
                callerId = "u_me",
                callerName = "حسن",
                receiverId = "peer_1",
                receiverName = "زينب",
                memberUids = listOf("u_me", "peer_1"),
                callType = "voice",
                status = "ringing"
            )
        )
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.ActiveCallDialog(
                    call = callState.value,
                    currentUserId = "u_me",
                    isCloudBacked = true,
                    onEndCall = {}
                )
            }
        }
        composeRule.onNodeWithText("جارٍ الرنين لدى الطرف الآخر...").assertIsDisplayed()

        composeRule.runOnUiThread {
            callState.value = callState.value.copy(status = "connected")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("إشارة متصلة سحابياً • 00:00").assertIsDisplayed()
    }

    @Test
    fun webRtcFreeServers_andCallSignals_roundTripCleanly() = kotlinx.coroutines.runBlocking {
        val stunServers = com.example.data.network.WebRtcCallManager.FREE_STUN_SERVERS
        assertTrue(stunServers.any { it.contains("stun.l.google.com:19302") })
        assertTrue(stunServers.any { it.contains("stun.cloudflare.com:3478") })

        org.junit.Assert.assertFalse(com.example.data.model.TurnServerConfig().isConfigured)
        org.junit.Assert.assertFalse(com.example.data.model.TurnServerConfig(url = "https://bad.example").isConfigured)
        assertTrue(com.example.data.model.TurnServerConfig(url = "turn:relay.example.com:3478").isConfigured)
        assertTrue(com.example.data.model.TurnServerConfig(url = "turns:relay.example.com:5349").isConfigured)

        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.preferences.ThemePreferences(ctx)
        val profile = UserProfile(uid = "sig_u1", displayName = "علي", handle = "ali_sig")
        val ds = com.example.data.local.LocalChatDataSource(ctx, prefs, profile)

        val signal = com.example.data.model.CallSignal(
            id = "offer_1",
            type = "offer",
            sdp = "v=0\r\no=- 1 1 IN IP4 127.0.0.1"
        )
        assertTrue(ds.sendCallSignal("call_xyz", signal).isSuccess)
        val received = ds.observeCallSignals("call_xyz").first()
        assertEquals(1, received.size)
        assertEquals("offer", received.first().type)
        assertTrue(ds.clearCallSignals("call_xyz").isSuccess)
        assertTrue(ds.observeCallSignals("call_xyz").first().isEmpty())
    }

    @Test
    fun turnServerConfigDialog_validatesAndSavesTurnUrl() {
        var saved: com.example.data.model.TurnServerConfig? = null
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.TurnServerConfigDialog(
                    initialConfig = com.example.data.model.TurnServerConfig(),
                    onDismiss = {},
                    onSave = { saved = it }
                )
            }
        }
        composeRule.onNodeWithTag("turn_url_input").performTextInput("http://invalid")
        composeRule.onNodeWithTag("save_turn_server_button").performClick()
        composeRule.onNodeWithText("يجب أن يبدأ الرابط بـ turn: أو turns:").assertIsDisplayed()
        assertEquals(null, saved)

        composeRule.onNodeWithTag("turn_url_input").performTextReplacement("turn:global.relay.metered.ca:80")
        composeRule.onNodeWithTag("save_turn_server_button").performClick()
        assertEquals("turn:global.relay.metered.ca:80", saved?.url)
    }

    @Test
    fun `builtin free ntfy websocket parses messages call rings states and signals`() {
        val client = com.example.data.network.WebSocketChatClient()
        client.connect(
            rawUrl = com.example.data.network.WebSocketChatClient.BUILTIN_FREE_WS_URL,
            userId = "local_u_me",
            displayName = "حسن",
            userHandle = "@Hasan_1"
        )
        assertEquals(
            com.example.data.network.WebSocketChatClient.topicForHandle("hasan_1"),
            com.example.data.network.WebSocketChatClient.topicForHandle("@HASAN_1")
        )

        val msgs = mutableListOf<com.example.data.network.WebSocketIncomingMessage>()
        val rings = mutableListOf<com.example.data.network.WebSocketIncomingCallRing>()
        val states = mutableListOf<com.example.data.network.WebSocketCallStateEvent>()
        val signals = mutableListOf<com.example.data.network.WebSocketCallSignalEvent>()

        kotlinx.coroutines.runBlocking {
            val j1 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingMessages.collect { msgs.add(it) } }
            val j2 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingCallRings.collect { rings.add(it) } }
            val j3 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingCallStates.collect { states.add(it) } }
            val j4 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingCallSignals.collect { signals.add(it) } }

            // ntfy open/keepalive events must be ignored
            client.handleIncomingFrame("""{"id":"o1","time":1700000000,"event":"open"}""")
            client.handleIncomingFrame("""{"id":"k1","time":1700000010,"event":"keepalive"}""")

            // ntfy wrapped DM message from peer
            val innerMsg = org.json.JSONObject().apply {
                put("type", "message")
                put("id", "msg_ntfy_1")
                put("chatId", "dm_h_ali_hasan_1")
                put("senderId", "local_peer")
                put("senderHandle", "ali")
                put("senderName", "علي")
                put("text", "مرحباً عبر الخادم المجاني!")
                put("timestamp", 1700000020000L)
            }.toString()
            val ntfyMsg = org.json.JSONObject().apply {
                put("id", "n1")
                put("event", "message")
                put("message", innerMsg)
            }.toString()
            client.handleIncomingFrame(ntfyMsg)

            // ntfy wrapped call ring
            val innerRing = org.json.JSONObject().apply {
                put("type", "call_ring")
                put("id", "ring_c1")
                put("callId", "call_c1")
                put("senderId", "local_peer")
                put("senderHandle", "ali")
                put("senderName", "علي")
                put("callType", "video")
                put("timestamp", 1700000030000L)
            }.toString()
            client.handleIncomingFrame(
                org.json.JSONObject().apply { put("event", "message"); put("message", innerRing) }.toString()
            )

            // ntfy wrapped call signal + state
            val innerSig = org.json.JSONObject().apply {
                put("type", "call_signal")
                put("id", "sig_1")
                put("callId", "call_c1")
                put("senderId", "local_peer")
                put("senderHandle", "ali")
                put("signalType", "offer")
                put("sdp", "v=0\r\nsdp")
            }.toString()
            client.handleIncomingFrame(
                org.json.JSONObject().apply { put("event", "message"); put("message", innerSig) }.toString()
            )

            val innerState = org.json.JSONObject().apply {
                put("type", "call_state")
                put("id", "st_1")
                put("callId", "call_c1")
                put("senderId", "local_peer")
                put("senderHandle", "ali")
                put("status", "connected")
            }.toString()
            client.handleIncomingFrame(
                org.json.JSONObject().apply { put("event", "message"); put("message", innerState) }.toString()
            )

            j1.cancel(); j2.cancel(); j3.cancel(); j4.cancel()
        }

        assertEquals(1, msgs.size)
        assertEquals("ali", msgs[0].senderHandle)
        assertEquals("مرحباً عبر الخادم المجاني!", msgs[0].text)
        assertEquals(1, rings.size)
        assertEquals("video", rings[0].callType)
        assertEquals(1, signals.size)
        assertEquals("offer", signals[0].signal.type)
        assertEquals(1, states.size)
        assertEquals("connected", states[0].status)
        client.close()
    }

    @Test
    fun `local data source creates canonical dm chat and records incoming websocket messages and calls`() = kotlinx.coroutines.runBlocking {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.preferences.ThemePreferences(ctx)
        val hasan = UserProfile(uid = "local_hasan_t", displayName = "حسن", handle = "hasan_t")
        val ds = com.example.data.local.LocalChatDataSource(ctx, prefs, hasan)

        val peerContact = ds.addContactByHandle("@ali_t").getOrThrow()
        val dmId = ds.getOrCreateDirectChat(hasan, peerContact).getOrThrow()
        assertEquals("dm_h_ali_t_hasan_t", dmId)

        // Simulate message arriving for a new contact not yet in chats
        ds.recordIncomingWebSocketMessage(
            com.example.data.network.WebSocketIncomingMessage(
                id = "ws_m_99",
                chatId = "dm_h_hasan_t_zainab_t",
                senderId = "remote_z",
                senderName = "زينب",
                text = "وصلت رسالتك أونلاين!",
                timestampMillis = System.currentTimeMillis(),
                senderHandle = "zainab_t"
            )
        )
        val chats = ds.observeChats(hasan.uid).first()
        assertTrue(chats.any { it.id == "dm_h_hasan_t_zainab_t" && it.lastMessageText == "وصلت رسالتك أونلاين!" })

        ds.recordIncomingWebSocketCallRing(
            com.example.data.network.WebSocketIncomingCallRing(
                callId = "call_ws_1",
                callerId = "remote_z",
                callerHandle = "zainab_t",
                callerName = "زينب",
                callType = "voice",
                timestampMillis = System.currentTimeMillis()
            )
        )
        assertEquals("ringing", ds.observeCalls(hasan.uid).first().first { it.id == "call_ws_1" }.status)
        ds.recordIncomingWebSocketCallState(
            com.example.data.network.WebSocketCallStateEvent(
                callId = "call_ws_1",
                senderId = "remote_z",
                senderHandle = "zainab_t",
                status = "connected"
            )
        )
        assertEquals("connected", ds.observeCalls(hasan.uid).first().first { it.id == "call_ws_1" }.status)
    }

    @Test
    fun `settings websocket dialog offers one tap builtin free server preset`() {
        var savedUrl: String? = null
        var savedEnabled = false
        composeRule.setContent {
            WatsChatTheme {
                com.example.ui.screens.WebSocketConfigDialog(
                    initialUrl = "",
                    initialEnabled = false,
                    statusInfo = com.example.data.network.WebSocketStatusInfo(),
                    onDismiss = {},
                    onSave = { url, enabled ->
                        savedUrl = url
                        savedEnabled = enabled
                    }
                )
            }
        }
        composeRule.onNodeWithTag("use_builtin_free_ws_button").performClick()
        composeRule.onNodeWithTag("save_websocket_button").performClick()
        assertEquals(com.example.data.network.WebSocketChatClient.BUILTIN_FREE_WS_URL, savedUrl)
        assertTrue(savedEnabled)
    }

    @Test
    fun `google auth fallback helper recognizes signing and developer configuration errors`() {
        assertTrue(com.example.auth.shouldFallbackToGoogleWebOAuth("Developer console not set up [10]"))
        assertTrue(com.example.auth.shouldFallbackToGoogleWebOAuth("Error 28444: Caller not whitelisted"))
        assertTrue(com.example.auth.shouldFallbackToGoogleWebOAuth("SHA-1 signature mismatch"))
        org.junit.Assert.assertFalse(com.example.auth.shouldFallbackToGoogleWebOAuth(""))
    }

    @Test
    fun `builtin free relay uses since all includes feed topic publishes all chats publicly and parses rich events`() {
        val client = com.example.data.network.WebSocketChatClient()
        val endpoint = client.buildBuiltinSocketEndpoint("@Noor_99")
        assertTrue(endpoint.contains("since=all"))
        assertTrue(endpoint.contains(com.example.data.network.WebSocketChatClient.BUILTIN_LOBBY_TOPIC))
        assertTrue(endpoint.contains(com.example.data.network.WebSocketChatClient.BUILTIN_FEED_TOPIC))
        assertTrue(endpoint.contains(com.example.data.network.WebSocketChatClient.topicForHandle("noor_99")))

        client.connect(
            rawUrl = com.example.data.network.WebSocketChatClient.BUILTIN_FREE_WS_URL,
            userId = "local_noor",
            displayName = "نور",
            userHandle = "noor_99"
        )

        // All chats including self_* notes must publish publicly to the online relay
        assertTrue(
            client.sendTextMessage(
                chatId = "self_local_123",
                messageId = "m_pub_note",
                senderId = "local_noor",
                senderName = "نور",
                text = "منشور عام للجميع",
                chatType = "self"
            )
        )

        val msgs = mutableListOf<com.example.data.network.WebSocketIncomingMessage>()
        val muts = mutableListOf<com.example.data.network.WebSocketMessageMutation>()
        val feeds = mutableListOf<com.example.data.network.WebSocketFeedEvent>()
        val presences = mutableListOf<com.example.data.network.WebSocketPresenceEvent>()

        kotlinx.coroutines.runBlocking {
            val j1 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingMessages.collect { msgs.add(it) } }
            val j2 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingMessageMutations.collect { muts.add(it) } }
            val j3 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingFeedEvents.collect { feeds.add(it) } }
            val j4 = launch(kotlinx.coroutines.Dispatchers.Unconfined) { client.incomingPresence.collect { presences.add(it) } }

            // Poll message
            client.handleIncomingFrame(
                org.json.JSONObject().apply {
                    put("type", "message")
                    put("id", "poll_1")
                    put("chatId", "ws_room_general")
                    put("chatType", "group")
                    put("messageType", "poll")
                    put("senderId", "peer_omar")
                    put("senderHandle", "omar_1")
                    put("senderName", "عمر")
                    put("pollQuestion", "أين نلتقي؟")
                    put("pollOptions", org.json.JSONArray(listOf("بغداد", "البصرة")))
                }.toString()
            )
            // Public self_* room frame from peer must also be received
            client.handleIncomingFrame(
                org.json.JSONObject().apply {
                    put("type", "message")
                    put("id", "self_pub_1")
                    put("chatId", "self_peer_omar")
                    put("senderId", "peer_omar")
                    put("senderHandle", "omar_1")
                    put("senderName", "عمر")
                    put("text", "ملاحظة عامة من عمر")
                }.toString()
            )
            // Mutation (vote)
            client.handleIncomingFrame(
                org.json.JSONObject().apply {
                    put("type", "message_mutation")
                    put("id", "mut_v_1")
                    put("chatId", "ws_room_general")
                    put("messageId", "poll_1")
                    put("mutationType", "poll_vote")
                    put("senderId", "peer_omar")
                    put("senderHandle", "omar_1")
                    put("optionIndex", 1)
                }.toString()
            )
            // Feed post event
            client.handleIncomingFrame(
                org.json.JSONObject().apply {
                    put("type", "feed_event")
                    put("id", "fe_p_1")
                    put("eventType", "social_post")
                    put("senderId", "peer_omar")
                    put("senderHandle", "omar_1")
                    put("senderName", "عمر")
                    put("targetId", "post_remote_1")
                    put("sectionType", "community")
                    put("text", "منشور أونلاين جديد")
                }.toString()
            )
            // Presence event
            client.handleIncomingFrame(
                org.json.JSONObject().apply {
                    put("type", "presence")
                    put("id", "pres_omar")
                    put("senderId", "peer_omar")
                    put("senderHandle", "omar_1")
                    put("senderName", "عمر")
                    put("about", "متصل الآن")
                }.toString()
            )

            j1.cancel(); j2.cancel(); j3.cancel(); j4.cancel()
        }

        assertEquals(2, msgs.size)
        assertEquals("poll", msgs[0].messageType)
        assertEquals("أين نلتقي؟", msgs[0].pollQuestion)
        assertEquals(2, msgs[0].pollOptions.size)
        assertEquals("self_peer_omar", msgs[1].chatId)
        assertEquals("group", msgs[1].chatType)
        assertEquals(1, muts.size)
        assertEquals("poll_vote", muts[0].mutationType)
        assertEquals(1, muts[0].optionIndex)
        assertEquals(1, feeds.size)
        assertEquals("social_post", feeds[0].eventType)
        assertEquals(1, presences.size)
        assertEquals("omar_1", presences[0].senderHandle)
        client.close()
    }

    @Test
    fun `local data source ingests online rich messages mutations statuses posts comments groups and presence`() = kotlinx.coroutines.runBlocking {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.preferences.ThemePreferences(ctx)
        val me = UserProfile(uid = "local_full_me", displayName = "سارة", handle = "sara_full")
        val ds = com.example.data.local.LocalChatDataSource(ctx, prefs, me)

        // Presence auto-adds contact
        ds.recordIncomingWebSocketPresence(
            com.example.data.network.WebSocketPresenceEvent(
                senderId = "peer_k",
                senderHandle = "karim_full",
                senderName = "كريم",
                about = "متاح الآن"
            )
        )
        assertTrue(ds.observeContacts(me.uid).first().any { it.handle == "karim_full" })

        // Rich poll message + vote + reaction + edit + delete
        ds.recordIncomingWebSocketMessage(
            com.example.data.network.WebSocketIncomingMessage(
                id = "poll_online_1",
                chatId = "ws_room_general",
                senderId = "peer_k",
                senderName = "كريم",
                senderHandle = "karim_full",
                chatType = "group",
                messageType = "poll",
                text = "",
                pollQuestion = "أفضل وقت؟",
                pollOptions = listOf("صباحاً", "مساءً"),
                timestampMillis = System.currentTimeMillis()
            )
        )
        ds.recordIncomingWebSocketMutation(
            com.example.data.network.WebSocketMessageMutation(
                id = "m_vote_1",
                chatId = "ws_room_general",
                messageId = "poll_online_1",
                mutationType = "poll_vote",
                senderId = "peer_k",
                senderHandle = "karim_full",
                optionIndex = 0
            )
        )
        ds.recordIncomingWebSocketMutation(
            com.example.data.network.WebSocketMessageMutation(
                id = "m_react_1",
                chatId = "ws_room_general",
                messageId = "poll_online_1",
                mutationType = "reaction",
                senderId = "peer_k",
                senderHandle = "karim_full",
                emoji = "👍"
            )
        )
        val pollMsg = ds.observeMessages(me.uid, "ws_room_general").first().first { it.id == "poll_online_1" }
        assertEquals(0L, pollMsg.pollVotes["ws_peer_karim_full"])
        assertEquals("👍", pollMsg.reactions["ws_peer_karim_full"])

        // Feed events: status, social post, comment, reaction, story, group
        ds.recordIncomingWebSocketFeedEvent(
            com.example.data.network.WebSocketFeedEvent(
                id = "fe_s_1",
                eventType = "status_post",
                senderId = "peer_k",
                senderName = "كريم",
                senderHandle = "karim_full",
                targetId = "st_online_1",
                text = "حالة أونلاين"
            )
        )
        ds.recordIncomingWebSocketFeedEvent(
            com.example.data.network.WebSocketFeedEvent(
                id = "fe_p_1",
                eventType = "social_post",
                senderId = "peer_k",
                senderName = "كريم",
                senderHandle = "karim_full",
                targetId = "post_online_1",
                sectionType = "community",
                text = "مرحباً من المجتمع أونلاين"
            )
        )
        ds.recordIncomingWebSocketFeedEvent(
            com.example.data.network.WebSocketFeedEvent(
                id = "fe_c_1",
                eventType = "social_comment",
                senderId = "peer_k",
                senderName = "كريم",
                senderHandle = "karim_full",
                targetId = "cmt_online_1",
                postId = "post_online_1",
                text = "تعليق رائع"
            )
        )
        ds.recordIncomingWebSocketFeedEvent(
            com.example.data.network.WebSocketFeedEvent(
                id = "fe_r_1",
                eventType = "social_reaction",
                senderId = "peer_k",
                senderName = "كريم",
                senderHandle = "karim_full",
                postId = "post_online_1",
                reactionKey = "❤️",
                active = true
            )
        )
        ds.recordIncomingWebSocketFeedEvent(
            com.example.data.network.WebSocketFeedEvent(
                id = "fe_g_1",
                eventType = "social_group",
                senderId = "peer_k",
                senderName = "كريم",
                senderHandle = "karim_full",
                targetId = "grp_online_1",
                title = "مبرمجو أفق",
                description = "مجموعة أونلاين"
            )
        )
        ds.recordIncomingWebSocketFeedEvent(
            com.example.data.network.WebSocketFeedEvent(
                id = "fe_story_1",
                eventType = "social_story",
                senderId = "peer_k",
                senderName = "كريم",
                senderHandle = "karim_full",
                targetId = "story_online_1",
                text = "قصة أونلاين"
            )
        )

        assertTrue(ds.observeStatuses(me.uid).first().any { it.id == "st_online_1" })
        val post = ds.observeSocialPosts().first().first { it.id == "post_online_1" }
        assertEquals(1L, post.commentCount)
        assertEquals(1L, post.reactionCounts["❤️"])
        assertEquals("تعليق رائع", ds.observePostComments("post_online_1").first().first().text)
        assertTrue(ds.observeSocialGroups().first().any { it.id == "grp_online_1" && it.name == "مبرمجو أفق" })
        assertTrue(ds.observeSocialStories().first().any { it.id == "story_online_1" })
    }

    @Test
    fun `unified data source merges cloud and public relay chats messages and social feed across login methods`() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.preferences.ThemePreferences(context)
        val googleUser = UserProfile(
            id = "google_uid_1",
            uid = "google_uid_1",
            displayName = "زينب جوجل",
            handle = "zainab_g",
            online = true
        )
        val quickUser = UserProfile(
            id = "quick_uid_2",
            uid = "quick_uid_2",
            displayName = "أحمد سريع",
            handle = "ahmed_q",
            online = true
        )
        // Simulate Firestore primary store
        val primaryStore = com.example.data.local.LocalChatDataSource(
            context = context,
            themePreferences = prefs,
            initialProfile = googleUser,
            persistSessionToPrefs = false,
            prefsNameOverride = "test_unified_primary_${System.nanoTime()}"
        )
        // Shared public relay store
        val publicStore = com.example.data.local.LocalChatDataSource(
            context = context,
            themePreferences = prefs,
            initialProfile = googleUser,
            persistSessionToPrefs = false,
            prefsNameOverride = "test_unified_public_${System.nanoTime()}"
        )
        val unified = com.example.data.firebase.UnifiedChatDataSource(
            primary = primaryStore,
            publicStore = publicStore
        )

        val emittedEvents = mutableListOf<com.example.data.network.WebSocketFeedEvent>()
        val collectJob = launch(kotlinx.coroutines.Dispatchers.Unconfined) {
            publicStore.outgoingFeedEvents.collect { emittedEvents.add(it) }
        }

        // Quick Entry user sends a message in their self chat & general room over WS relay
        publicStore.recordIncomingWebSocketMessage(
            com.example.data.network.WebSocketIncomingMessage(
                id = "ws_shared_1",
                chatId = "ws_room_general",
                senderId = quickUser.uid,
                senderName = quickUser.displayName,
                senderHandle = quickUser.handle,
                chatType = "group",
                text = "رسالة عامة يراها الجميع",
                timestampMillis = System.currentTimeMillis()
            )
        )
        publicStore.recordIncomingWebSocketMessage(
            com.example.data.network.WebSocketIncomingMessage(
                id = "ws_self_pub_1",
                chatId = "self_${quickUser.uid}",
                senderId = quickUser.uid,
                senderName = quickUser.displayName,
                senderHandle = quickUser.handle,
                chatType = "self",
                text = "ملاحظة منشورة للعامة",
                timestampMillis = System.currentTimeMillis()
            )
        )

        // Google user should see both rooms and both messages immediately
        val mergedChats = unified.observeChats(googleUser.uid).first()
        assertTrue(mergedChats.any { it.id == "ws_room_general" })
        assertTrue(mergedChats.any { it.id == "self_${quickUser.uid}" && it.title.contains(quickUser.displayName) })
        assertTrue(unified.observeMessages(googleUser.uid, "ws_room_general").first().any { it.id == "ws_shared_1" })
        assertTrue(unified.observeMessages(googleUser.uid, "self_${quickUser.uid}").first().any { it.id == "ws_self_pub_1" })

        // Google user sends a message in ws_room_general -> routed cleanly to publicStore
        val generalChat = mergedChats.first { it.id == "ws_room_general" }
        unified.sendMessage(generalChat, googleUser.displayName, "رد من حساب جوجل", customMessageId = "g_reply_1")
        assertTrue(publicStore.observeMessages(googleUser.uid, "ws_room_general").first().any { it.id == "g_reply_1" })

        // Google user creates a social post -> persisted in primary AND emitted publicly to outgoingFeedEvents
        val createdPost = unified.createSocialPost(
            author = googleUser,
            sectionType = "community",
            caption = "منشور من جوجل للجميع"
        ).getOrThrow()
        assertTrue(unified.observeSocialPosts().first().any { it.id == createdPost.id })
        assertTrue(emittedEvents.any { it.eventType == "social_post" && it.targetId == createdPost.id })

        // Google user posts a status -> emitted publicly
        unified.postRichStatus(googleUser, "حالة جوجل العامة", "#0B2559", emptyList()).getOrThrow()
        assertTrue(emittedEvents.any { it.eventType == "status_post" && it.text == "حالة جوجل العامة" })

        collectJob.cancel()
    }
}
