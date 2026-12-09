import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  orderBy,
  writeBatch,
  serverTimestamp,
  Timestamp
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";

const ADMIN_EMAIL = "smartprintableofficial@gmail.com";
const FIRESTORE_DATABASE_ID = "ai-studio-android-pinkorap-2aa5147e-073c-41b6-933a-b9c3d554a637";

// If deploying a Web App under this Firebase project, paste your Web App's appId from Firebase Console > Project Settings.
const firebaseConfig = {
  apiKey: "AIzaSyChQX7_lbiN_PcUdr55DD7N-WedOpLf6ww",
  authDomain: "gen-lang-client-0893209351.firebaseapp.com",
  projectId: "gen-lang-client-0893209351",
  storageBucket: "gen-lang-client-0893209351.firebasestorage.app",
  messagingSenderId: "73643769655",
  appId: "1:73643769655:web:pinkoraadminpanel"
};

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);

const $ = (id) => document.getElementById(id);

let unsubscribers = [];
let cachedUsers = [];
let cachedPayments = [];
let cachedPlans = [];
let cachedTickets = [];

function showToast(msg) {
  const el = $("statusToast");
  el.textContent = msg;
  el.classList.remove("hidden");
  setTimeout(() => el.classList.add("hidden"), 3200);
}

function showAuthError(msg) {
  const el = $("authError");
  el.textContent = msg;
  el.classList.remove("hidden");
}

$("googleSignInBtn").addEventListener("click", async () => {
  $("authError").classList.add("hidden");
  try {
    const provider = new GoogleAuthProvider();
    provider.setCustomParameters({ prompt: "select_account" });
    await signInWithPopup(auth, provider);
  } catch (err) {
    showAuthError(err.message || "Google Sign-In failed.");
  }
});

$("signOutBtn").addEventListener("click", async () => {
  unsubscribers.forEach((u) => u());
  unsubscribers = [];
  await signOut(auth);
});

document.querySelectorAll(".nav-item").forEach((btn) => {
  btn.addEventListener("click", () => {
    document.querySelectorAll(".nav-item").forEach((b) => b.classList.remove("active"));
    document.querySelectorAll(".tab-panel").forEach((p) => p.classList.remove("active"));
    btn.classList.add("active");
    const tabId = btn.dataset.tab;
    $(`tab-${tabId}`).classList.add("active");
    $("pageTitle").textContent = btn.textContent.replace(/\d+$/, "").trim();
  });
});

onAuthStateChanged(auth, async (user) => {
  if (!user) {
    $("authGate").classList.remove("hidden");
    $("adminShell").classList.add("hidden");
    return;
  }
  if ((user.email || "").toLowerCase() !== ADMIN_EMAIL || !user.emailVerified) {
    showAuthError(`Access denied for ${user.email || "unknown account"}. Only verified ${ADMIN_EMAIL} is permitted.`);
    await signOut(auth);
    return;
  }

  $("authGate").classList.add("hidden");
  $("adminShell").classList.remove("hidden");
  $("adminEmailLabel").textContent = user.email;
  startRealtimeListeners();
});

function startRealtimeListeners() {
  unsubscribers.forEach((u) => u());
  unsubscribers = [];

  unsubscribers.push(
    onSnapshot(collection(db, "users"), (snap) => {
      cachedUsers = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderUsers();
      updateOverviewStats();
    })
  );

  unsubscribers.push(
    onSnapshot(query(collection(db, "payment_requests"), orderBy("createdAt", "desc")), (snap) => {
      cachedPayments = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderPayments();
      updateOverviewStats();
    })
  );

  unsubscribers.push(
    onSnapshot(query(collection(db, "plans"), orderBy("sortOrder", "asc")), (snap) => {
      cachedPlans = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderPlans();
    })
  );

  unsubscribers.push(
    onSnapshot(query(collection(db, "support_messages"), orderBy("createdAt", "desc")), (snap) => {
      cachedTickets = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderSupportTickets();
      updateOverviewStats();
    })
  );

  unsubscribers.push(
    onSnapshot(doc(db, "app_config", "payment"), (snap) => {
      if (!snap.exists()) return;
      const data = snap.data();
      $("cfgPayeeName").value = data.payeeName || "Pinkora PDF";
      $("cfgUpiId").value = data.upiId || "";
      $("cfgQrUrl").value = data.qrImageUrl || "";
      $("cfgInstructions").value = data.instructions || "";
      $("cfgPaymentEnabled").checked = data.paymentEnabled !== false;
      updateQrPreview(data.qrImageUrl || "");
    })
  );

  unsubscribers.push(
    onSnapshot(doc(db, "app_config", "features"), (snap) => {
      if (!snap.exists()) return;
      const d = snap.data();
      $("featAdsEnabled").checked = d.adsEnabled === true;
      $("featMaintenanceMode").checked = d.maintenanceMode === true;
      $("featMaintenanceMsg").value = d.maintenanceMessage || "";
      $("featFreeMaxPages").value = d.freeMaxPagesPerDoc ?? 5;
      $("featFreeMaxScans").value = d.freeMaxScansPerDay ?? 10;
      $("featFreeMaxMerge").value = d.freeMaxMergeFiles ?? 2;
    })
  );

  unsubscribers.push(
    onSnapshot(doc(db, "app_config", "announcements"), (snap) => {
      if (!snap.exists()) return;
      const d = snap.data();
      $("annEnabled").checked = d.enabled === true;
      $("annTitle").value = d.title || "";
      $("annMessage").value = d.message || "";
    })
  );
}

function updateOverviewStats() {
  $("statUsers").textContent = cachedUsers.length;
  const now = Date.now();
  const premCount = cachedUsers.filter((u) => {
    if ((u.plan || "").toLowerCase() !== "premium") return false;
    if (!u.premiumUntil) return true;
    return u.premiumUntil.toMillis() > now;
  }).length;
  $("statPremium").textContent = premCount;

  const pendingCount = cachedPayments.filter((p) => p.status === "pending").length;
  $("statPending").textContent = pendingCount;
  $("pendingBadge").textContent = pendingCount;
  $("pendingBadge").classList.toggle("hidden", pendingCount === 0);

  const openTickets = cachedTickets.filter((t) => t.status !== "resolved").length;
  $("statTickets").textContent = openTickets;
  $("openTicketsBadge").textContent = openTickets;
  $("openTicketsBadge").classList.toggle("hidden", openTickets === 0);
}

function updateQrPreview(url) {
  const wrap = $("cfgQrPreviewWrap");
  if (url && (url.startsWith("http") || url.startsWith("data:image/"))) {
    $("cfgQrPreviewImg").src = url;
    wrap.classList.remove("hidden");
  } else {
    wrap.classList.add("hidden");
  }
}

$("cfgQrUrl").addEventListener("input", (e) => updateQrPreview(e.target.value));

$("cfgQrFileInput").addEventListener("change", (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  const reader = new FileReader();
  reader.onload = () => {
    const img = new Image();
    img.onload = () => {
      const canvas = document.createElement("canvas");
      const maxDim = 420;
      const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
      canvas.width = Math.round(img.width * scale);
      canvas.height = Math.round(img.height * scale);
      canvas.getContext("2d").drawImage(img, 0, 0, canvas.width, canvas.height);
      const dataUrl = canvas.toDataURL("image/png");
      $("cfgQrUrl").value = dataUrl;
      updateQrPreview(dataUrl);
      showToast("QR image compressed and loaded.");
    };
    img.src = reader.result;
  };
  reader.readAsDataURL(file);
});

$("paymentConfigForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  await setDoc(doc(db, "app_config", "payment"), {
    payeeName: $("cfgPayeeName").value.trim(),
    upiId: $("cfgUpiId").value.trim(),
    qrImageUrl: $("cfgQrUrl").value.trim(),
    instructions: $("cfgInstructions").value.trim(),
    paymentEnabled: $("cfgPaymentEnabled").checked,
    updatedAt: serverTimestamp()
  });
  showToast("Payment settings saved.");
});

$("planForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const id = $("planId").value.trim();
  if (!id) return;
  const features = $("planFeatures").value
    .split("\n")
    .map((s) => s.trim())
    .filter(Boolean);

  await setDoc(doc(db, "plans", id), {
    id,
    name: $("planName").value.trim(),
    price: Number($("planPrice").value || 0),
    originalPrice: Number($("planOriginalPrice").value || 0),
    currency: "INR",
    durationDays: Number($("planDurationDays").value || 30),
    sortOrder: Number($("planSortOrder").value || 0),
    badge: $("planBadge").value.trim(),
    features,
    isActive: $("planIsActive").checked,
    updatedAt: serverTimestamp()
  });
  showToast(`Saved plan ${id}.`);
});

function renderPlans() {
  const container = $("plansListContainer");
  container.innerHTML = "";
  cachedPlans.forEach((plan) => {
    const el = document.createElement("div");
    el.className = "item-card";
    el.innerHTML = `
      <div class="row-between">
        <strong>${escapeHtml(plan.name)} (${escapeHtml(plan.id)})</strong>
        <span class="badge ${plan.isActive ? "approved" : "rejected"}">${plan.isActive ? "Active" : "Inactive"}</span>
      </div>
      <div class="muted">${escapeHtml(plan.currency || "INR")} ${plan.price} (orig ${plan.originalPrice || 0}) • ${plan.durationDays} days • ${escapeHtml(plan.badge || "No badge")}</div>
      <div style="display:flex;gap:8px;">
        <button class="btn btn-outline edit-plan-btn">Edit</button>
        <button class="btn btn-danger del-plan-btn">Delete</button>
      </div>
    `;
    el.querySelector(".edit-plan-btn").addEventListener("click", () => {
      $("planId").value = plan.id;
      $("planName").value = plan.name || "";
      $("planPrice").value = plan.price || 0;
      $("planOriginalPrice").value = plan.originalPrice || 0;
      $("planDurationDays").value = plan.durationDays || 30;
      $("planSortOrder").value = plan.sortOrder || 0;
      $("planBadge").value = plan.badge || "";
      $("planFeatures").value = (plan.features || []).join("\n");
      $("planIsActive").checked = plan.isActive !== false;
    });
    el.querySelector(".del-plan-btn").addEventListener("click", async () => {
      await deleteDoc(doc(db, "plans", plan.id));
      showToast(`Deleted plan ${plan.id}.`);
    });
    container.appendChild(el);
  });
}

$("paymentFilter").addEventListener("change", renderPayments);

function renderPayments() {
  const filter = $("paymentFilter").value;
  const container = $("paymentsTableContainer");
  container.innerHTML = "";
  const list = cachedPayments.filter((p) => filter === "all" || p.status === filter);
  if (list.length === 0) {
    container.innerHTML = `<p class="muted">No ${filter} payment requests.</p>`;
    return;
  }

  list.forEach((req) => {
    const el = document.createElement("div");
    el.className = "item-card";
    const createdStr = req.createdAt ? req.createdAt.toDate().toLocaleString() : "Just now";
    el.innerHTML = `
      <div class="row-between">
        <div>
          <strong>${escapeHtml(req.userName || req.payerName || "User")}</strong> (${escapeHtml(req.userEmail || req.userId)})
          <div class="muted">${escapeHtml(req.planName)} • ${escapeHtml(req.currency || "INR")} ${req.amount} • UTR: <strong>${escapeHtml(req.utr)}</strong></div>
          <div class="muted">Phone: ${escapeHtml(req.payerPhone || "N/A")} • ${createdStr}</div>
        </div>
        <span class="badge ${req.status}">${escapeHtml(req.status)}</span>
      </div>
      ${req.screenshotPreviewBase64 ? `<img class="screenshot-thumb" src="${req.screenshotPreviewBase64}" alt="Payment proof" />` : ""}
      ${req.status === "pending" ? `
        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <input type="text" class="admin-note-input" placeholder="Optional admin note..." style="flex:1;min-width:180px;" />
          <button class="btn btn-success approve-btn">Approve &amp; Activate</button>
          <button class="btn btn-danger reject-btn">Reject</button>
        </div>
      ` : `<div class="muted">Admin Note: ${escapeHtml(req.adminNote || "—")}</div>`}
    `;

    if (req.status === "pending") {
      const noteInput = el.querySelector(".admin-note-input");
      el.querySelector(".approve-btn").addEventListener("click", async () => {
        await approvePaymentRequest(req, noteInput.value.trim());
      });
      el.querySelector(".reject-btn").addEventListener("click", async () => {
        await updateDoc(doc(db, "payment_requests", req.id), {
          status: "rejected",
          adminNote: noteInput.value.trim() || "UTR could not be verified.",
          updatedAt: serverTimestamp()
        });
        showToast("Payment request rejected.");
      });
    }
    container.appendChild(el);
  });
}

async function approvePaymentRequest(req, adminNote) {
  const plan = cachedPlans.find((p) => p.id === req.planId);
  const durationDays = plan ? Number(plan.durationDays || 30) : 30;
  const userRef = doc(db, "users", req.userId);
  const userSnap = await getDoc(userRef);

  let baseTime = Date.now();
  if (userSnap.exists()) {
    const existingUntil = userSnap.data().premiumUntil;
    if (existingUntil && existingUntil.toMillis() > baseTime) {
      baseTime = existingUntil.toMillis();
    }
  }
  const newExpiry = durationDays >= 3650
    ? null
    : Timestamp.fromDate(new Date(baseTime + durationDays * 24 * 60 * 60 * 1000));

  const batch = writeBatch(db);
  batch.update(doc(db, "payment_requests", req.id), {
    status: "approved",
    adminNote: adminNote || "Verified & activated",
    updatedAt: serverTimestamp()
  });
  batch.set(userRef, {
    plan: "premium",
    premiumPlanId: req.planId,
    premiumUntil: newExpiry,
    updatedAt: serverTimestamp()
  }, { merge: true });
  await batch.commit();
  showToast(`Activated ${req.planName} for ${req.userEmail || req.userId}!`);
}

$("userSearchInput").addEventListener("input", renderUsers);

function renderUsers() {
  const q = ($("userSearchInput").value || "").toLowerCase();
  const container = $("usersListContainer");
  container.innerHTML = "";
  const list = cachedUsers.filter((u) =>
    !q || (u.email || "").toLowerCase().includes(q) || (u.displayName || "").toLowerCase().includes(q)
  );
  if (list.length === 0) {
    container.innerHTML = `<p class="muted">No users found.</p>`;
    return;
  }

  list.forEach((u) => {
    const expiry = u.premiumUntil ? u.premiumUntil.toDate().toLocaleDateString() : (u.plan === "premium" ? "Lifetime" : "—");
    const el = document.createElement("div");
    el.className = "item-card";
    el.innerHTML = `
      <div class="row-between">
        <div>
          <strong>${escapeHtml(u.displayName || "User")}</strong> • <span class="muted">${escapeHtml(u.email || u.id)}</span>
          <div class="muted">Plan ID: ${escapeHtml(u.premiumPlanId || "none")} • Expiry: ${expiry} • Daily Scans: ${u.dailyScanCount || 0}</div>
        </div>
        <span class="badge ${u.plan === "premium" ? "premium" : "free"}">${escapeHtml(u.plan || "free")}</span>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        <button class="btn btn-success grant-30-btn">Grant 30d Pro</button>
        <button class="btn btn-outline grant-365-btn">Grant 1yr Pro</button>
        <button class="btn btn-danger revoke-btn">Set Free</button>
      </div>
    `;
    el.querySelector(".grant-30-btn").addEventListener("click", () => setUserPlan(u.id, "premium", 30));
    el.querySelector(".grant-365-btn").addEventListener("click", () => setUserPlan(u.id, "premium", 365));
    el.querySelector(".revoke-btn").addEventListener("click", () => setUserPlan(u.id, "free", 0));
    container.appendChild(el);
  });
}

async function setUserPlan(uid, plan, days) {
  const expiry = plan === "premium"
    ? Timestamp.fromDate(new Date(Date.now() + days * 24 * 60 * 60 * 1000))
    : null;
  await updateDoc(doc(db, "users", uid), {
    plan,
    premiumPlanId: plan === "premium" ? `admin_${days}d` : "",
    premiumUntil: expiry,
    updatedAt: serverTimestamp()
  });
  showToast(`Updated user ${uid} to ${plan}.`);
}

$("featuresForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  await setDoc(doc(db, "app_config", "features"), {
    adsEnabled: $("featAdsEnabled").checked,
    maintenanceMode: $("featMaintenanceMode").checked,
    maintenanceMessage: $("featMaintenanceMsg").value.trim(),
    freeMaxPagesPerDoc: Number($("featFreeMaxPages").value || 5),
    freeMaxScansPerDay: Number($("featFreeMaxScans").value || 10),
    freeMaxMergeFiles: Number($("featFreeMaxMerge").value || 2),
    minAppVersion: 1,
    updatedAt: serverTimestamp()
  });
  showToast("Feature flags saved.");
});

$("announcementForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  await setDoc(doc(db, "app_config", "announcements"), {
    enabled: $("annEnabled").checked,
    title: $("annTitle").value.trim(),
    message: $("annMessage").value.trim(),
    updatedAt: serverTimestamp()
  });
  showToast("Announcement saved.");
});

function renderSupportTickets() {
  const container = $("supportListContainer");
  container.innerHTML = "";
  if (cachedTickets.length === 0) {
    container.innerHTML = `<p class="muted">No support messages yet.</p>`;
    return;
  }
  cachedTickets.forEach((t) => {
    const el = document.createElement("div");
    el.className = "item-card";
    el.innerHTML = `
      <div class="row-between">
        <div>
          <strong>[${escapeHtml(t.category || "other")}] ${escapeHtml(t.subject || "No Subject")}</strong>
          <div class="muted">From: ${escapeHtml(t.userName || "")} (${escapeHtml(t.userEmail || t.userId)})</div>
        </div>
        <span class="badge ${t.status === "resolved" ? "resolved" : "open"}">${escapeHtml(t.status || "open")}</span>
      </div>
      <p style="margin:4px 0;">${escapeHtml(t.message || "")}</p>
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        <input type="text" class="reply-input" value="${escapeHtml(t.adminReply || "")}" placeholder="Reply to user..." style="flex:1;min-width:200px;" />
        <button class="btn btn-primary reply-btn">Reply &amp; Resolve</button>
      </div>
    `;
    const replyInput = el.querySelector(".reply-input");
    el.querySelector(".reply-btn").addEventListener("click", async () => {
      await updateDoc(doc(db, "support_messages", t.id), {
        adminReply: replyInput.value.trim(),
        status: "resolved",
        updatedAt: serverTimestamp()
      });
      showToast("Ticket marked resolved.");
    });
    container.appendChild(el);
  });
}

$("seedDefaultsBtn").addEventListener("click", async () => {
  const batch = writeBatch(db);
  batch.set(doc(db, "app_config", "features"), {
    adsEnabled: false,
    maintenanceMode: false,
    maintenanceMessage: "",
    minAppVersion: 1,
    freeMaxPagesPerDoc: 5,
    freeMaxScansPerDay: 10,
    freeMaxMergeFiles: 2,
    updatedAt: serverTimestamp()
  }, { merge: true });

  batch.set(doc(db, "app_config", "payment"), {
    payeeName: "Pinkora PDF",
    upiId: "",
    qrImageUrl: "",
    paymentEnabled: true,
    instructions: "Scan QR or tap Pay with UPI App, complete payment, and submit your 12-digit UTR / Transaction ID.",
    updatedAt: serverTimestamp()
  }, { merge: true });

  batch.set(doc(db, "app_config", "announcements"), {
    enabled: false,
    title: "",
    message: "",
    updatedAt: serverTimestamp()
  }, { merge: true });

  const defaults = [
    {
      id: "monthly_pro",
      name: "Monthly Pro",
      price: 99,
      originalPrice: 199,
      currency: "INR",
      durationDays: 30,
      badge: "Popular",
      sortOrder: 1,
      isActive: true,
      features: ["Unlimited pages & daily scans", "Multi-language OCR & Searchable PDF", "Magic Color & Shadow Removal", "E-Signatures, Watermark & Lock PDF"]
    },
    {
      id: "yearly_pro",
      name: "Yearly Pro",
      price: 599,
      originalPrice: 1188,
      currency: "INR",
      durationDays: 365,
      badge: "Best Value",
      sortOrder: 2,
      isActive: true,
      features: ["Everything in Monthly Pro", "Cloud Metadata Backup", "Priority Support", "Save 50% annually"]
    },
    {
      id: "lifetime_pro",
      name: "Lifetime Pro",
      price: 1499,
      originalPrice: 2999,
      currency: "INR",
      durationDays: 36500,
      badge: "One-Time",
      sortOrder: 3,
      isActive: true,
      features: ["One-time payment forever", "All current & future Pro tools", "Zero subscriptions"]
    }
  ];
  defaults.forEach((p) => {
    batch.set(doc(db, "plans", p.id), { ...p, updatedAt: serverTimestamp() }, { merge: true });
  });

  await batch.commit();
  showToast("Default Plans & Config seeded!");
});

function escapeHtml(str) {
  return String(str || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}
