// OPTIONAL: sends a push notification (FCM) to every supporter of a report when its status changes.
// Deploy with:  firebase deploy --only functions   (requires the Blaze plan)
const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");
admin.initializeApp();

const TEXT = {
  ASSIGNED: "Your complaint has been assigned to a maintenance team.",
  IN_PROGRESS: "Work has started on your complaint.",
  PENDING_VERIFICATION: "The issue was marked fixed. Please verify the resolution.",
  RESOLVED: "Your complaint is now resolved. Thank you!",
  REOPENED: "Your complaint was reopened.",
};

exports.notifyOnStatusChange = onDocumentUpdated("reports/{reportId}", async (event) => {
  const before = event.data.before.data();
  const after = event.data.after.data();
  if (!before || !after || before.status === after.status || !TEXT[after.status]) return;

  const tokens = [];
  for (const uid of after.supporterIds || []) {
    const u = await admin.firestore().doc(`users/${uid}`).get();
    const t = u.exists ? u.data().fcmToken : null;
    if (t) tokens.push(t);
  }
  if (!tokens.length) return;
  await admin.messaging().sendEachForMulticast({
    tokens,
    notification: { title: "CivicSense", body: TEXT[after.status] },
    data: { reportId: event.params.reportId },
  });
});
