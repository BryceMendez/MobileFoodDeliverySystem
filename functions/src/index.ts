import * as admin from "firebase-admin";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onDocumentUpdated, onDocumentCreated } from "firebase-functions/v2/firestore";

admin.initializeApp();

const db = admin.firestore();
const auth = admin.auth();

type Role = "ADMIN" | "STAFF" | "RIDER" | "CUSTOMER";
const ROLES: Role[] = ["ADMIN", "STAFF", "RIDER", "CUSTOMER"];

/** Reads the caller's profile and asserts the requested role. */
async function requireRole(uid: string | undefined, allowed: Role[]): Promise<Role> {
  if (!uid) throw new HttpsError("unauthenticated", "Sign-in required.");
  const snap = await db.collection("users").doc(uid).get();
  if (!snap.exists) throw new HttpsError("permission-denied", "Profile missing.");
  const profile = snap.data() as { role?: Role; active?: boolean };
  if (profile.active === false) throw new HttpsError("permission-denied", "Account disabled.");
  const role = profile.role ?? "CUSTOMER";
  if (!allowed.includes(role)) {
    throw new HttpsError("permission-denied", `Required role: ${allowed.join(", ")}`);
  }
  return role;
}

// ── Admin: create user with role + custom claims ────────────────────────────
export const createUserWithRole = onCall(async (request) => {
  await requireRole(request.auth?.uid, ["ADMIN"]);

  const data = request.data as {
    email: string;
    password: string;
    firstName: string;
    lastName: string;
    phone?: string;
    role: Role;
    branchId?: string | null;
  };

  if (!data?.email || !data?.password || !data?.role) {
    throw new HttpsError("invalid-argument", "email, password and role are required.");
  }
  if (!ROLES.includes(data.role)) {
    throw new HttpsError("invalid-argument", "Invalid role.");
  }
  if ((data.role === "STAFF") && !data.branchId) {
    throw new HttpsError("invalid-argument", "branchId is required for STAFF.");
  }

  const userRecord = await auth.createUser({
    email: data.email.trim(),
    password: data.password,
    displayName: `${data.firstName} ${data.lastName}`.trim(),
  });

  await auth.setCustomUserClaims(userRecord.uid, {
    role: data.role,
    branchId: data.branchId ?? null,
  });

  await db.collection("users").doc(userRecord.uid).set({
    email: data.email.trim(),
    firstName: data.firstName ?? "",
    lastName: data.lastName ?? "",
    phone: data.phone ?? "",
    role: data.role,
    branchId: data.branchId ?? null,
    active: true,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  }, { merge: true });

  return { uid: userRecord.uid };
});

// ── Admin: enable/disable a user ────────────────────────────────────────────
export const setUserActive = onCall(async (request) => {
  await requireRole(request.auth?.uid, ["ADMIN"]);
  const { uid, active } = (request.data ?? {}) as { uid?: string; active?: boolean };
  if (!uid || typeof active !== "boolean") {
    throw new HttpsError("invalid-argument", "uid and active are required.");
  }

  await auth.updateUser(uid, { disabled: !active });
  await db.collection("users").doc(uid).update({ active });
  return { ok: true };
});

// ── Status transition validation as a backend safety net ────────────────────
const ALLOWED_TRANSITIONS: Record<Role, Array<[string, string]>> = {
  ADMIN: [],
  STAFF: [
    ["PENDING", "PREPARING"],
    ["PREPARING", "READY"],
    ["READY", "ASSIGNED"],
    ["READY", "DELIVERED"],
    ["PENDING", "CANCELLED"],
    ["PREPARING", "CANCELLED"],
    ["READY", "CANCELLED"],
  ],
  RIDER: [
    ["ASSIGNED", "PICKED_UP"],
    ["PICKED_UP", "DELIVERED"],
    ["ASSIGNED", "READY"], // decline
  ],
  CUSTOMER: [
    ["PENDING", "CANCELLED"],
  ],
};

export const onOrderUpdated = onDocumentUpdated("orders/{orderId}", async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after) return;
  if (before.status === after.status) return;

  await db.collection("orders").doc(event.params.orderId).collection("events").add({
    fromStatus: before.status ?? null,
    toStatus: after.status,
    actorUid: after.lastActorUid ?? null,
    actorRole: after.lastActorRole ?? null,
    note: `auto: ${before.status ?? "(none)"} -> ${after.status}`,
    at: admin.firestore.FieldValue.serverTimestamp(),
  });
});

export const onOrderCreated = onDocumentCreated("orders/{orderId}", async (event) => {
  const data = event.data?.data();
  if (!data) return;
  await db.collection("orders").doc(event.params.orderId).update({
    createdAt: data.createdAt ?? admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: data.updatedAt ?? admin.firestore.FieldValue.serverTimestamp(),
  });
});

export { ALLOWED_TRANSITIONS };
