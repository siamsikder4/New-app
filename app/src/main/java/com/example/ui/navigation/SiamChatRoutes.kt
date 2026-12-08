package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object ChatsHomeRoute

@Serializable
data object PeopleDiscoverRoute

@Serializable
data object ProfileSettingsRoute

@Serializable
data class ChatDetailRoute(val conversationId: String)

@Serializable
data object CreateGroupRoute

@Serializable
data class GroupInfoRoute(val conversationId: String)

@Serializable
data class UserProfileViewRoute(val userId: String)
