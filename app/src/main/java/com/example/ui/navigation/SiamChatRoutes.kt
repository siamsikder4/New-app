package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object PeopleDiscoverRoute

@Serializable
data object FeedTabRoute

@Serializable
data object LikesTabRoute

@Serializable
data object ChatsHomeRoute

@Serializable
data object ProfileTabRoute

@Serializable
data object SettingsRoute

@Serializable
data class EditProfileRoute(val initialTab: Int = 0)

@Serializable
data class ChatDetailRoute(val conversationId: String)

@Serializable
data object CreateGroupRoute

@Serializable
data class GroupInfoRoute(val conversationId: String)

@Serializable
data class UserProfileViewRoute(val userId: String)
