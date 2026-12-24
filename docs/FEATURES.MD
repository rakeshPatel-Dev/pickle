# FEATURES.md

# Pickle
**Private Real-Time Messaging & Meal Coordination Application**

> A lightweight, private communication application designed for coordinating everyday activities, especially breakfast, lunch, and dinner among hostel roommates and friends.

## 1. Product Overview

Pickle is a private Android messaging application for a small group of trusted users. It combines essential instant messaging capabilities with specialized meal-coordination features.

The application aims to eliminate unnecessary WhatsApp conversations used for short messages such as "Let's go for dinner", "Coming?", and "Wait for me".

### Product Goals

- Provide instant communication between a small group of users.
- Make meal coordination quick and effortless.
- Support both individual and group conversations.
- Deliver messages and notifications reliably.
- Maintain message history locally and remotely.
- Work across different Android devices.
- Remain lightweight, simple, and private.

### Target Users

- Maximum registered users: 5.
- Platform: Android.
- Distribution: Private APK distribution.
- Connectivity: Internet connection required for live communication.

---

## 2. Authentication & User Management

### 2.1 Registration

- Invitation-based registration.
- Username and password authentication.
- Unique username validation.
- User profile creation.
- Secure session management.
- Logout functionality.

### 2.2 User Profiles

Each user should have:

- Unique user ID.
- Username.
- Display name.
- Optional profile picture.
- Account creation date.
- Last active information.

### 2.3 User Discovery

- View other registered users.
- Start individual conversations.
- Create group conversations.
- Add existing users to groups.

### 2.4 Invitation System

- Generate invitation codes.
- Validate invitation codes during registration.
- Support expiration and single-use invitations.
- Prevent unauthorized registration.

---

## 3. Conversations

The application supports two conversation types.

### 3.1 Individual Conversations

- Start a private conversation with another registered user.
- Send and receive messages in real time.
- View conversation history.
- Display the latest message in the conversation list.
- Display unread message counts.
- View online status and last seen.

### 3.2 Group Conversations

- Create a group.
- Set a group name.
- Add existing registered users.
- View group members.
- Display member count.
- Send and receive group messages.
- View group message history.
- Leave a group.
- Remove members (any group member can manage members — no owner role in v1).
- Change group information (any group member can rename the group in v1).

### Group Constraints

- Maximum registered users across the application: 5.
- A user can participate in multiple conversations.
- Group membership is restricted to registered users.
- Only authorized members can access group content.

---

## 4. Real-Time Messaging

Messaging is the application's primary communication feature.

### 4.1 Text Messaging

- Send text messages.
- Receive messages in real time.
- Display sender information.
- Display message timestamps.
- Support multiline messages.
- Preserve message ordering.
- Display consecutive messages from the same sender appropriately.
- Show the latest message in the conversation list.

### 4.2 Message Status

Support three message states:

| Status | Meaning |
|---|---|
| Sent | Message successfully stored by the backend. |
| Delivered | Message synchronized to the recipient's device. |
| Read | Recipient has opened and acknowledged the message. |

For group conversations, delivery and read status must be tracked separately for each recipient.

### 4.3 Message Interactions

- Reply to a specific message.
- Copy message text.
- Edit sent messages (within 2 minutes of sending).
- Delete sent messages.
- Display edited-message indicators.
- Display deleted-message placeholders where appropriate.

### 4.4 Message Synchronization

- Real-time synchronization through persistent connections.
- Automatically update conversations when new messages arrive.
- Synchronize message history between devices.
- Recover missed messages after reconnection.
- Prevent duplicate messages.
- Preserve message ordering.
- Handle temporary network interruptions.

### 4.5 Message History

- Load recent messages when opening a conversation.
- Load older messages through pagination.
- Store synchronized messages locally.
- Maintain consistent message history across devices.
- Support offline access to previously synchronized messages.

---

## 5. Real-Time Presence & Activity

### 5.1 Online Status

- Show whether a user is currently online.
- Display last-seen information.
- Update presence when users connect or disconnect.
- Handle unexpected disconnections.

### 5.2 Typing Indicators

- Display when another user is typing.
- Support individual and group conversations.
- Automatically clear indicators after typing stops or the connection closes.
- Avoid persisting typing events as messages.

### 5.3 Active Conversation

- Identify which conversation a user currently has open.
- Update read status when messages are viewed.
- Avoid marking messages as read merely because a notification was received.

---

## 6. Meal Coordination

Meal coordination is the application's distinguishing feature.

Instead of sending ordinary text messages, users can send structured meal invitations.

### 6.1 Quick Meal Invitations

Provide dedicated actions for:

- Breakfast
- Lunch
- Dinner

A user can send an invitation with one interaction.

Example:

**Dinner invitation**

"Let's go for dinner!"

The invitation should appear as a specialized message card rather than an ordinary text bubble.

### 6.2 Meal Invitation Information

Each invitation should contain:

- Invitation ID.
- Sender ID.
- Conversation ID.
- Meal type.
- Creation timestamp.
- Optional scheduled time.
- Expiration timestamp.
- Invitation status.

### 6.3 Invitation Responses

Recipients can respond using predefined actions:

| Response | Meaning |
|---|---|
| Going | Will join the meal. |
| Maybe | Not yet confirmed. |
| Not going | Cannot join. |
| Wait for me | Will join shortly. |

### 6.4 Invitation Updates

- Display responses from participants.
- Update invitation status in real time.
- Allow users to change their response.
- Show who has accepted or declined.
- Notify participants when relevant responses arrive.
- Expire invitations automatically.
- Prevent responses to expired invitations.

### 6.5 Meal Coordination in Groups

- Send meal invitations to group conversations.
- Allow every group member to respond independently.
- Display participation counts.
- Display individual responses.
- Notify the group about invitation updates.

### 6.6 Meal Invitation Expiration

- Invitations should have a configurable expiration period.
- Expired invitations remain visible in message history.
- Expired invitations cannot receive new responses.
- Expiration should be enforced by the backend, not only by the Android application.

---

## 7. Notifications

Notifications must work even when the application is in the background or terminated.

### 7.1 Message Notifications

- Notify users about incoming messages.
- Display sender name.
- Display a message preview.
- Open the corresponding conversation when tapped.
- Group notifications from the same conversation where appropriate.

### 7.2 Meal Notifications

- Notify users about new meal invitations.
- Notify invitation senders about participant responses.
- Provide notification actions where supported.
- Avoid unnecessary notifications for expired invitations.

### 7.3 Notification Preferences

Users should be able to:

- Enable or disable message notifications.
- Enable or disable meal notifications.
- Mute individual conversations.
- Mute group conversations.

### 7.4 Notification Reliability

- Register and maintain FCM device tokens.
- Handle token refresh.
- Support multiple devices per account.
- Avoid sending notifications to the sender unnecessarily.
- Avoid duplicate notifications.
- Handle notification permission restrictions.

---

## 8. Offline Support & Synchronization

The application should remain usable when internet connectivity is temporarily unavailable.

### 8.1 Offline Capabilities

- Open previously synchronized conversations.
- Read cached messages.
- View cached profiles and group information.
- Compose messages without connectivity.
- Queue outgoing messages.

### 8.2 Synchronization

- Automatically retry pending messages.
- Synchronize messages after reconnection.
- Prevent duplicate submissions.
- Reconcile server and local message states.
- Synchronize read receipts.
- Recover missed real-time events through database synchronization.

### 8.3 Local Persistence

Use Room as the local database.

Store:

- Conversations.
- Conversation members.
- Messages.
- Message receipts.
- Cached profiles.
- Pending outgoing messages.
- Local synchronization metadata.

The local database should act as the primary data source for the user interface.

---

## 9. User Interface & Experience

### 9.1 Main Navigation

The application should have a simple navigation structure:

- Conversations
- Groups
- Profile / Settings

### 9.2 Conversation List

Each conversation item should display:

- Conversation name or recipient name.
- Profile or group image.
- Latest message preview.
- Latest message timestamp.
- Unread message count.
- Relevant notification or mute indicators.

### 9.3 Chat Screen

The chat screen should include:

- Message history.
- Message input field.
- Send button.
- Meal invitation shortcuts.
- Typing indicators.
- Message status indicators.
- Message reply interaction.

### 9.4 Group Screen

- Group information.
- Member list.
- Member count.
- Group management actions.
- Group notification preferences.

### 9.5 Design Principles

- Native Android experience.
- Material 3 design system.
- Minimal and distraction-free interface.
- Fast navigation.
- Smooth scrolling.
- Consistent message bubbles.
- Accessible touch targets.
- Support light and dark themes.

---

## 10. Security & Privacy

### Authentication

- Secure authentication through Supabase Auth.
- Protected application sessions.
- Secure credential handling.
- Invitation-only account creation.

### Authorization

- Implement Row Level Security.
- Only conversation members can access messages.
- Only authorized users can manage group membership.
- Users cannot access other users' private information.
- Validate all sensitive operations on the backend.

### Data Protection

- HTTPS/TLS for network communication.
- Never expose service-role or secret keys in the Android application.
- Store sensitive local information using appropriate Android security mechanisms.
- Protect FCM credentials.
- Validate message content and input.
- Use server-generated timestamps.

### Privacy

- No public user discovery.
- No public groups.
- No advertising or tracking requirements.
- No unnecessary personal information collection.

---

## 11. Settings

### Account Settings

- View profile.
- Update display name.
- Update profile picture.
- Change password.
- Logout.

### Application Settings

- Light theme.
- Dark theme.
- System theme.
- Notification preferences.
- Muted conversations.
- About application.
- Application version.

---

## 12. Technical & Architectural Requirements

### Android Application

| Component | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Architecture | MVVM + Repository |
| Asynchronous operations | Kotlin Coroutines + Flow |
| Dependency injection | Hilt |
| Local database | Room |
| Navigation | Navigation Compose |

### Backend

| Component | Technology |
|---|---|
| Database | Supabase PostgreSQL |
| Authentication | Supabase Auth |
| Real-time messaging | Supabase Realtime |
| Authorization | PostgreSQL RLS |
| Server-side operations | Supabase Edge Functions |
| Push notifications | Firebase Cloud Messaging |

### Architectural Principles

- Feature-oriented project structure.
- Separation of UI, domain and data layers.
- Repository pattern.
- Local-first UI synchronization.
- Server-authoritative message persistence.
- Idempotent message submission.
- Explicit synchronization states.
- Proper error handling and retry mechanisms.
- Secure server-side notification delivery.

---

## 13. Features Explicitly Out of Scope

The following features are intentionally excluded from the initial application.

- Voice and video calling.
- Audio messages.
- Image and video sharing.
- Document and file sharing.
- Stories or status updates.
- Public channels.
- Public communities.
- Contact synchronization.
- Phone-number discovery.
- Message forwarding.
- Message reactions.
- Stickers and GIFs.
- Chatbots and AI assistants.
- Web and desktop applications.
- Multi-tenant organization management.
- Administrative dashboards.
- Complex end-to-end encryption infrastructure.

These features may be reconsidered in future versions if there is a genuine requirement.

---

## 14. Non-Functional Requirements

### Performance

- Fast application startup.
- Responsive conversation navigation.
- Smooth message scrolling.
- Efficient local database queries.
- Minimal unnecessary network requests.
- Lightweight APK.

### Reliability

- No silent message loss after server acceptance.
- Reliable synchronization after reconnection.
- Idempotent message submission.
- Correct message ordering.
- Graceful handling of network failures.

### Scalability

The initial application is designed for a maximum of five registered users.

The architecture should remain modular enough to accommodate additional users without requiring a complete rewrite.

### Maintainability

- Clear package organization.
- Consistent naming conventions.
- Reusable UI components.
- Centralized error handling.
- Testable repositories and business logic.
- Database migrations under version control.

---

## 15. MVP Acceptance Criteria

The first release is considered functional when all the following conditions are satisfied:

- [ ] A user can register through a valid invitation.
- [ ] Users can authenticate and maintain their sessions.
- [ ] Users can view other registered users.
- [ ] Users can create individual conversations.
- [ ] Users can create group conversations.
- [ ] Users can send and receive text messages.
- [ ] Messages appear in real time on connected devices.
- [ ] Messages are persisted in PostgreSQL.
- [ ] Previously synchronized messages remain available offline.
- [ ] Pending outgoing messages synchronize after reconnection.
- [ ] Push notifications work in the background.
- [ ] Delivery and read receipts work correctly.
- [ ] Online presence works correctly.
- [ ] Typing indicators work correctly.
- [ ] Users can send breakfast, lunch and dinner invitations.
- [ ] Recipients can respond to meal invitations.
- [ ] Invitation responses synchronize in real time.
- [ ] Group members can coordinate meals.
- [ ] Unauthorized users cannot access conversations.
- [ ] The application can be installed through a privately distributed APK.

---

## 16. Development Priorities

| Priority | Features |
|---|---|
| P0 | Authentication, profiles, conversations, text messaging, real-time synchronization |
| P0 | Local persistence, offline message queue, push notifications |
| P1 | Groups, delivery receipts, read receipts, presence |
| P1 | Meal invitations, responses and expiration |
| P2 | Typing indicators, message editing, deletion and replies |
| P2 | Mute settings, themes and additional UX improvements |

**P0:** Required for the first usable release.

**P1:** Required for the complete initial product experience.

**P2:** Enhancements that can follow after core functionality is stable.

---

## 17. Product Philosophy

Pickle is not intended to compete with WhatsApp, Telegram or other general-purpose messaging platforms.

It is designed around a specific everyday problem: communicating with a small group of people without creating unnecessary noise in existing messaging applications.

The product should prioritize:

1. Simplicity over feature quantity.
2. Reliability over visual complexity.
3. Fast interactions over unnecessary navigation.
4. Purposeful notifications over notification volume.
5. A specialized meal-coordination experience over generic messaging features.

**The objective is to make coordinating everyday activities as effortless as sending a single message.**