import test from 'node:test';
import fs from 'node:fs';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from '@firebase/rules-unit-testing';
import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  query,
  where,
  getDocs,
  serverTimestamp,
  writeBatch,
} from 'firebase/firestore';

const PROJECT_ID = 'gen-lang-client-0893209351';
const DATABASE_ID = 'ai-studio-android-pinkorap-2aa5147e-073c-41b6-933a-b9c3d554a637';

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8080,
    },
  });
});

test.after(async () => {
  await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

const adminCtx = () =>
  testEnv.authenticatedContext('admin-uid', {
    email: 'smartprintableofficial@gmail.com',
    email_verified: true,
  });

const unverifiedAdminCtx = () =>
  testEnv.authenticatedContext('fake-admin-uid', {
    email: 'smartprintableofficial@gmail.com',
    email_verified: false,
  });

const userCtx = (uid = 'user-1') =>
  testEnv.authenticatedContext(uid, {
    email: `${uid}@example.com`,
    email_verified: true,
  });

const anonCtx = () => testEnv.unauthenticatedContext();

test('Unauthenticated reads and writes are denied everywhere', async () => {
  const db = anonCtx().firestore(DATABASE_ID);
  await assertFails(getDoc(doc(db, 'plans', 'monthly')));
  await assertFails(getDoc(doc(db, 'app_config', 'payment')));
  await assertFails(getDoc(doc(db, 'users', 'user-1')));
  await assertFails(
    setDoc(doc(db, 'users', 'user-1'), {
      uid: 'user-1',
      email: 'a@b.com',
      displayName: 'A',
      plan: 'free',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test('User profile creation & privilege escalation protection', async () => {
  const db1 = userCtx('user-1').firestore(DATABASE_ID);
  const db2 = userCtx('user-2').firestore(DATABASE_ID);

  // User cannot self-assign premium plan on create
  await assertFails(
    setDoc(doc(db1, 'users', 'user-1'), {
      uid: 'user-1',
      email: 'u1@example.com',
      displayName: 'User One',
      plan: 'premium',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // User CAN create own free profile
  await assertSucceeds(
    setDoc(doc(db1, 'users', 'user-1'), {
      uid: 'user-1',
      email: 'u1@example.com',
      displayName: 'User One',
      plan: 'free',
      dailyScanCount: 0,
      lastScanDate: '2026-12-08',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // User cannot escalate own plan on update
  await assertFails(
    updateDoc(doc(db1, 'users', 'user-1'), {
      plan: 'premium',
      updatedAt: serverTimestamp(),
    })
  );

  // User can update allowed fields (displayName, dailyScanCount)
  await assertSucceeds(
    updateDoc(doc(db1, 'users', 'user-1'), {
      displayName: 'User One Updated',
      dailyScanCount: 2,
      updatedAt: serverTimestamp(),
    })
  );

  // Another user cannot read or list user-1
  await assertFails(getDoc(doc(db2, 'users', 'user-1')));
  await assertFails(getDocs(collection(db2, 'users')));
});

test('Admin verified email vs unverified email enforcement', async () => {
  const unverifiedDb = unverifiedAdminCtx().firestore(DATABASE_ID);
  const verifiedAdminDb = adminCtx().firestore(DATABASE_ID);
  const regularDb = userCtx('user-1').firestore(DATABASE_ID);

  // Unverified admin email cannot write plans or app_config
  await assertFails(
    setDoc(doc(unverifiedDb, 'plans', 'monthly'), {
      id: 'monthly',
      name: 'Monthly',
      price: 99,
      currency: 'INR',
      durationDays: 30,
      isActive: true,
      updatedAt: serverTimestamp(),
    })
  );

  // Verified admin CAN write plans & app_config
  await assertSucceeds(
    setDoc(doc(verifiedAdminDb, 'plans', 'monthly'), {
      id: 'monthly',
      name: 'Monthly',
      price: 99,
      currency: 'INR',
      durationDays: 30,
      isActive: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    setDoc(doc(verifiedAdminDb, 'app_config', 'features'), {
      adsEnabled: false,
      maintenanceMode: false,
      updatedAt: serverTimestamp(),
    })
  );

  // Signed-in user can read plans and app_config, cannot write
  await assertSucceeds(getDoc(doc(regularDb, 'plans', 'monthly')));
  await assertSucceeds(getDoc(doc(regularDb, 'app_config', 'features')));
  await assertFails(
    setDoc(doc(regularDb, 'app_config', 'features'), { adsEnabled: false })
  );
});

test('Payment requests, atomic duplicate UTR guard, and admin approval', async () => {
  const u1Db = userCtx('user-1').firestore(DATABASE_ID);
  const u2Db = userCtx('user-2').firestore(DATABASE_ID);
  const adminDb = adminCtx().firestore(DATABASE_ID);

  await assertSucceeds(
    setDoc(doc(u1Db, 'users', 'user-1'), {
      uid: 'user-1',
      email: 'u1@example.com',
      displayName: 'User One',
      plan: 'free',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // User-1 submits pending payment + UTR reservation atomically
  const batch1 = writeBatch(u1Db);
  batch1.set(doc(u1Db, 'used_utrs', 'UTR12345678'), {
    userId: 'user-1',
    requestId: 'req-1',
    createdAt: serverTimestamp(),
  });
  batch1.set(doc(u1Db, 'payment_requests', 'req-1'), {
    id: 'req-1',
    userId: 'user-1',
    userEmail: 'u1@example.com',
    userName: 'User One',
    planId: 'monthly',
    planName: 'Monthly',
    amount: 99,
    currency: 'INR',
    utr: 'UTR12345678',
    payerName: 'User One',
    status: 'pending',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(batch1.commit());

  // Duplicate UTR by user-2 MUST fail atomically!
  const batchDup = writeBatch(u2Db);
  batchDup.set(doc(u2Db, 'used_utrs', 'UTR12345678'), {
    userId: 'user-2',
    requestId: 'req-2',
    createdAt: serverTimestamp(),
  });
  batchDup.set(doc(u2Db, 'payment_requests', 'req-2'), {
    id: 'req-2',
    userId: 'user-2',
    planId: 'monthly',
    planName: 'Monthly',
    amount: 99,
    currency: 'INR',
    utr: 'UTR12345678',
    status: 'pending',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertFails(batchDup.commit());

  // User-1 cannot self-approve own payment request
  await assertFails(
    updateDoc(doc(u1Db, 'payment_requests', 'req-1'), {
      status: 'approved',
      updatedAt: serverTimestamp(),
    })
  );

  // User-1 can query own requests, user-2 cannot read user-1's request
  await assertSucceeds(
    getDocs(query(collection(u1Db, 'payment_requests'), where('userId', '==', 'user-1')))
  );
  await assertFails(getDoc(doc(u2Db, 'payment_requests', 'req-1')));

  // Admin can approve payment request and upgrade user to premium
  await assertSucceeds(
    updateDoc(doc(adminDb, 'payment_requests', 'req-1'), {
      status: 'approved',
      adminNote: 'Verified UTR',
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    updateDoc(doc(adminDb, 'users', 'user-1'), {
      plan: 'premium',
      premiumPlanId: 'monthly',
      updatedAt: serverTimestamp(),
    })
  );
});

test('Cloud docs and support messages ownership & deletion', async () => {
  const u1Db = userCtx('user-1').firestore(DATABASE_ID);
  const u2Db = userCtx('user-2').firestore(DATABASE_ID);
  const adminDb = adminCtx().firestore(DATABASE_ID);

  await assertSucceeds(
    setDoc(doc(u1Db, 'users', 'user-1', 'cloud_docs', 'doc-1'), {
      id: 'doc-1',
      userId: 'user-1',
      title: 'Passport Scan',
      pageCount: 2,
      sizeBytes: 120400,
      folderName: 'IDs',
      isFavorite: true,
      bookmarks: [1],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(u2Db, 'users', 'user-1', 'cloud_docs', 'doc-1')));

  await assertSucceeds(
    setDoc(doc(u1Db, 'support_messages', 'msg-1'), {
      id: 'msg-1',
      userId: 'user-1',
      subject: 'Question',
      message: 'How to export PDF?',
      status: 'open',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(getDoc(doc(u2Db, 'support_messages', 'msg-1')));
  await assertSucceeds(
    updateDoc(doc(adminDb, 'support_messages', 'msg-1'), {
      status: 'resolved',
      adminReply: 'Tap Share -> Save Copy.',
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(deleteDoc(doc(u1Db, 'support_messages', 'msg-1')));
});
