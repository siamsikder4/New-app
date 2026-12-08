const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-siamchat-ddd6d15a-3a8a-4fc7-9fa5-66ead181bd44";

/**
 * Trusted server-side trigger that dispatches FCM push notifications
 * when a new message is written to Firestore, respecting each recipient's
 * private notification preferences and blocked user list.
 */
exports.notifyOnNewMessage = onDocumentCreated(
  {
    document: "conversations/{conversationId}/messages/{messageId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const message = event.data?.data();
    if (!message || message.type === "SYSTEM") return;

    const conversationId = event.params.conversationId;
    const db = admin.firestore();
    db.settings({ databaseId: DATABASE_ID });

    const convSnap = await db.collection("conversations").doc(conversationId).get();
    const conv = convSnap.data();
    if (!conv || !Array.isArray(conv.participantUids)) return;

    const isGroup = conv.type === "GROUP";
    const recipients = conv.participantUids.filter((uid) => uid !== message.senderId);
    if (recipients.length === 0) return;

    const tokens = [];
    for (const uid of recipients) {
      const settingsSnap = await db
        .collection("users")
        .doc(uid)
        .collection("private")
        .doc("settings")
        .get();
      const settings = settingsSnap.data();
      if (!settings || !settings.fcmToken) continue;
      if (Array.isArray(settings.blockedUids) && settings.blockedUids.includes(message.senderId)) {
        continue;
      }
      const allowed = isGroup ? settings.notifyGroup !== false : settings.notifyDirect !== false;
      if (allowed) {
        tokens.push(settings.fcmToken);
      }
    }

    if (tokens.length === 0) return;

    const title = isGroup ? `${conv.title}: ${message.senderName}` : message.senderName;
    const body =
      message.type === "TEXT"
        ? message.text
        : message.type === "IMAGE"
          ? "Sent a photo"
          : message.type === "VIDEO"
            ? "Sent a video"
            : message.type === "AUDIO"
              ? "Sent a voice message"
              : `Sent ${message.mediaName || "a file"}`;

    await admin.messaging().sendEachForMulticast({
      tokens,
      notification: { title, body },
      data: {
        conversationId,
        conversationType: conv.type || "DIRECT",
        title,
        body,
      },
      android: {
        priority: "high",
      },
    });
  }
);
