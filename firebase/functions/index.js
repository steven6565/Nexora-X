const functions = require("firebase-functions");
const admin = require("firebase-admin");
admin.initializeApp();

// Optional Cloud Function (requires Blaze billing plan for outbound calls).
exports.publishAnnouncement = functions.https.onCall(async (data, context) => {
  if (!context.auth || context.auth.token.admin !== true) {
    throw new functions.https.HttpsError("permission-denied", "Admin claim required.");
  }
  const title = String(data.title || "").slice(0, 120);
  const body = String(data.body || "").slice(0, 800);
  if (!title || !body) {
    throw new functions.https.HttpsError("invalid-argument", "Title and body required.");
  }
  const doc = await admin.firestore().collection("announcements").add({
    title,
    body,
    active: true,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    createdBy: context.auth.uid
  });
  return { id: doc.id, status: "published" };
});
