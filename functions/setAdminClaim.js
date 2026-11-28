/**
 * Grants Firebase Custom Claim `admin: true` AND creates `adminAccounts/{uid}` in Firestore.
 * Usage:
 *   export GOOGLE_APPLICATION_CREDENTIALS="/path/to/serviceAccountKey.json"
 *   node setAdminClaim.js user@example.com
 */
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

const DB_ID = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-683530da-40b3-45c5-b560-d531b4f663c6";
const email = process.argv[2];

if (!email) {
  console.error("Usage: node setAdminClaim.js <admin-email>");
  process.exit(1);
}

const app = admin.initializeApp();
const db = getFirestore(app, DB_ID);

async function grantAdmin() {
  const user = await admin.auth().getUserByEmail(email);
  await admin.auth().setCustomUserClaims(user.uid, { admin: true });
  await db.collection("adminAccounts").doc(user.uid).set({
    uid: user.uid,
    email: user.email,
    role: "SUPER_ADMIN",
    grantedAt: FieldValue.serverTimestamp(),
  });
  console.log(`Granted admin=true custom claim and adminAccounts/${user.uid} to ${email}.`);
  console.log("Ask the user to sign out and sign back in to refresh their ID token.");
}

grantAdmin().catch((err) => {
  console.error("Failed to grant admin claim:", err);
  process.exit(1);
});
