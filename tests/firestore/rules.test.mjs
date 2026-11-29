import { after, before, test } from 'node:test';
import { readFile } from 'node:fs/promises';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, collection, setDoc, getDoc, getDocs, updateDoc, deleteDoc, setLogLevel } from 'firebase/firestore';

setLogLevel('silent');
let env;
const record = {
  user_id: 'alice', title: 'Report', course: 'Mobile', description: 'Notes',
  due_date: 2_000_000, is_completed: false, reminder_time: 1_100_000,
  reminder_enabled: true, updated_at: 100, is_deleted: false,
};
const path = 'users/alice/assignments/report';
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-task-reminder',
    firestore: { rules: await readFile(new URL('../../firestore.rules', import.meta.url), 'utf8') },
  });
  await assertSucceeds(setDoc(doc(env.authenticatedContext('alice').firestore(), path), record));
});
after(async () => { await env?.cleanup(); });

test('owner can read, list, create and complete assignments', async () => {
  const db = env.authenticatedContext('alice').firestore();
  await assertSucceeds(getDoc(doc(db, path)));
  await assertSucceeds(getDocs(collection(db, 'users/alice/assignments')));
  await assertSucceeds(updateDoc(doc(db, path), { is_completed: true, updated_at: 101 }));
  await assertSucceeds(updateDoc(doc(db, path), { reminder_enabled: false, reminder_time: null, updated_at: 102 }));
  await assertSucceeds(updateDoc(doc(db, path), { reminder_enabled: true, reminder_time: 1_200_000, updated_at: 103 }));
  await assertFails(updateDoc(doc(db, path), { title: 'Stale edit', updated_at: 99 }));
});

test('signed-out users and other users cannot read, list or write', async () => {
  for (const ctx of [env.unauthenticatedContext(), env.authenticatedContext('bob')]) {
    const db = ctx.firestore();
    await assertFails(getDoc(doc(db, path)));
    await assertFails(getDocs(collection(db, 'users/alice/assignments')));
    await assertFails(setDoc(doc(db, path + '-foreign'), record));
    await assertFails(updateDoc(doc(db, path), { title: 'Hijacked', updated_at: 200 }));
    await assertFails(deleteDoc(doc(db, path)));
  }
});

test('create and update reject owner changes, unknown fields, invalid types, size and reminder times', async () => {
  const db = env.authenticatedContext('alice').firestore();
  const invalid = [
    { user_id: 'bob' }, { title: 1 }, { title: '' }, { title: 'x'.repeat(201) },
    { course: 'x'.repeat(121) }, { description: 'x'.repeat(5001) }, { isAdmin: true },
    { due_date: -1 }, { updated_at: 0 }, { updated_at: 253402300800000 },
    { reminder_time: null }, { reminder_time: 2_000_000 }, { is_completed: 'yes' },
  ];
  for (const [index, change] of invalid.entries()) {
    await assertFails(setDoc(doc(db, path + '-invalid-' + index), { ...record, ...change }));
    await assertFails(updateDoc(doc(db, path), { updated_at: 200, ...change }));
  }
  const { title, ...missing } = record;
  await assertFails(setDoc(doc(db, path + '-missing'), missing));
  await assertFails(setDoc(doc(db, path), missing));
});

test('deletion records cannot be removed or restored by an offline edit', async () => {
  const ref = doc(env.authenticatedContext('alice').firestore(), 'users/alice/assignments/deleted');
  await assertSucceeds(setDoc(ref, record));
  await assertSucceeds(updateDoc(ref, { is_deleted: true, updated_at: 101 }));
  await assertFails(updateDoc(ref, { is_deleted: false, updated_at: 200 }));
  await assertFails(deleteDoc(ref));
});
