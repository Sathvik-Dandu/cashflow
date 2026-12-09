// Security rules tests for Cashflow. Runs only against the local Firestore emulator
// (project "demo-cashflow"): never touches the real project.
//
//   cd firestore-tests && npm test

import { readFileSync } from 'node:fs';
import { after, before, beforeEach, describe, test } from 'node:test';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  Timestamp,
  deleteDoc,
  doc,
  getDoc,
  increment,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch,
} from 'firebase/firestore';

const WP = 'users/alice/workplaces/wp';
const now = () => Timestamp.now();

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-cashflow',
    firestore: { rules: readFileSync('../firestore.rules', 'utf8'), host: '127.0.0.1', port: 8085 },
  });
});

after(async () => { await env.cleanup(); });

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users/alice'), { name: 'Alice', email: 'alice@example.com', createdAt: now(), updatedAt: now() });
    await setDoc(doc(db, WP), { name: 'Personal', openingBalancePaise: 0, deleting: false, createdAt: now(), updatedAt: now() });
    await setDoc(doc(db, `${WP}/categories/food`), { name: 'Food', type: 'expense', createdAt: now(), updatedAt: now() });
  });
});

// One Firestore instance per person per test: a batch can't mix documents from different instances.
let dbs = {};
beforeEach(() => {
  dbs = {
    alice: env.authenticatedContext('alice').firestore(),
    bob: env.authenticatedContext('bob').firestore(),
    anon: env.unauthenticatedContext().firestore(),
  };
});
const alice = () => dbs.alice;
const bob = () => dbs.bob;
const anon = () => dbs.anon;

// ---- Shapes the app writes ----

const tx = (over = {}) => ({
  type: 'expense', amountPaise: 12_550, description: 'Lunch', categoryId: null,
  occurredAt: now(), source: 'manual', createdAt: now(), updatedAt: serverTimestamp(), ...over,
});
const record = (over = {}) => ({
  person: 'Meera', description: 'Tickets', amountPaise: 300_000, reimbursedPaise: 0,
  paidAt: now(), notes: '', dueAt: null, createdAt: now(), updatedAt: serverTimestamp(), ...over,
});
const lending = (over = {}) => ({
  person: 'Ravi', description: '', amountPaise: 100_000, repaidPaise: 0,
  lentAt: now(), notes: '', dueAt: null, createdAt: now(), updatedAt: serverTimestamp(), ...over,
});
const payment = (amountPaise) => ({ amountPaise, paidAt: now(), note: '', createdAt: now(), updatedAt: serverTimestamp() });

async function seed(path, data) {
  await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), path), data));
}
const seeded = (data) => ({ ...data, updatedAt: now() });

// ---- Tests ----

describe('isolation', () => {
  test('a stranger cannot read or write someone else\'s data', async () => {
    await assertFails(getDoc(doc(bob(), 'users/alice')));
    await assertFails(getDoc(doc(bob(), WP)));
    await assertFails(setDoc(doc(bob(), `${WP}/transactions/t1`), tx()));
    await assertFails(getDoc(doc(anon(), 'users/alice')));
  });

  test('the owner can read their own data', async () => {
    await assertSucceeds(getDoc(doc(alice(), 'users/alice')));
    await assertSucceeds(getDoc(doc(alice(), WP)));
  });

  test('unknown collections are closed', async () => {
    await assertFails(setDoc(doc(alice(), 'users/alice/secrets/x'), { a: 1 }));
    await assertFails(setDoc(doc(alice(), 'admin/x'), { a: 1 }));
  });
});

describe('profile', () => {
  test('valid profile update is accepted; extra fields and deletes are not', async () => {
    await assertSucceeds(setDoc(doc(alice(), 'users/alice'), { name: 'Alice K', email: 'alice@example.com', updatedAt: serverTimestamp() }, { merge: true }));
    await assertFails(setDoc(doc(alice(), 'users/alice'), { isAdmin: true }, { merge: true }));
    await assertFails(setDoc(doc(alice(), 'users/alice'), { name: '' }, { merge: true }));
    await assertFails(deleteDoc(doc(alice(), 'users/alice')));
  });
});

describe('workplaces', () => {
  const wp = (over = {}) => ({ name: 'Shop', openingBalancePaise: 50_000, deleting: false, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...over });

  test('creating a valid workplace works', async () => {
    await assertSucceeds(setDoc(doc(alice(), 'users/alice/workplaces/w2'), wp()));
  });

  test('bad workplaces are refused', async () => {
    await assertFails(setDoc(doc(alice(), 'users/alice/workplaces/w2'), wp({ deleting: true })));
    await assertFails(setDoc(doc(alice(), 'users/alice/workplaces/w2'), wp({ name: '' })));
    await assertFails(setDoc(doc(alice(), 'users/alice/workplaces/w2'), wp({ openingBalancePaise: 1.5 })));
    await assertFails(setDoc(doc(alice(), 'users/alice/workplaces/w2'), wp({ openingBalancePaise: 10 ** 15 })));
    await assertFails(setDoc(doc(alice(), 'users/alice/workplaces/w2'), wp({ updatedAt: Timestamp.fromMillis(0) })));
  });

  test('a workplace can be renamed, but its opening balance is fixed', async () => {
    await seed(WP, { name: 'Personal', openingBalancePaise: 1000, deleting: false, createdAt: now(), updatedAt: now() });
    await assertSucceeds(updateDoc(doc(alice(), WP), { name: 'Home', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(alice(), WP), { openingBalancePaise: 2000, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(alice(), WP), { createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  });

  test('a workplace marked for deletion cannot be edited back to life, or written into', async () => {
    await seed(WP, { name: 'Personal', openingBalancePaise: 0, deleting: true, createdAt: now(), updatedAt: now() });
    await assertFails(updateDoc(doc(alice(), WP), { deleting: false, updatedAt: serverTimestamp() }));
    await assertFails(setDoc(doc(alice(), `${WP}/transactions/t1`), tx()));
    await assertSucceeds(deleteDoc(doc(alice(), WP)));
  });
});

describe('transactions', () => {
  test('a valid expense and income are accepted, with or without a category', async () => {
    await assertSucceeds(setDoc(doc(alice(), `${WP}/transactions/t1`), tx()));
    await assertSucceeds(setDoc(doc(alice(), `${WP}/transactions/t2`), tx({ categoryId: 'food' })));
    await assertSucceeds(setDoc(doc(alice(), `${WP}/transactions/t3`), tx({ type: 'income' })));
  });

  test('bad amounts, types and fields are refused', async () => {
    const bad = [
      tx({ amountPaise: 0 }), tx({ amountPaise: -5 }), tx({ amountPaise: 10.5 }), tx({ amountPaise: '100' }),
      tx({ amountPaise: 10 ** 15 }), tx({ type: 'transfer' }), tx({ description: 'x'.repeat(121) }),
      tx({ categoryId: 'missing' }), tx({ extra: true }), tx({ updatedAt: Timestamp.fromMillis(0) }),
      tx({ linkedRecordId: 'r1' }),
    ];
    for (const [i, d] of bad.entries()) await assertFails(setDoc(doc(alice(), `${WP}/transactions/b${i}`), d));
  });

  test('a moved expense cannot be created on its own', async () => {
    await seed(`${WP}/reimbursements/r1`, seeded(record()));
    await assertFails(setDoc(doc(alice(), `${WP}/transactions/conv-r1`), tx({ source: 'transfer', linkedRecordId: 'r1', amountPaise: 300_000 })));
  });

  test('a manual expense cannot be turned into a moved one', async () => {
    await seed(`${WP}/transactions/t1`, seeded(tx()));
    await assertFails(setDoc(doc(alice(), `${WP}/transactions/t1`), tx({ source: 'transfer', linkedRecordId: 'r1' })));
  });
});

describe('lent money: the repaid total follows its repayments', () => {
  const L = `${WP}/lendings/l1`;

  test('a lending cannot claim more repaid than lent', async () => {
    await assertFails(setDoc(doc(alice(), L), lending({ repaidPaise: 200_000 })));
    await assertSucceeds(setDoc(doc(alice(), L), lending()));
  });

  test('a repayment needs the total to move by exactly its amount', async () => {
    await seed(L, seeded(lending()));
    await assertFails(setDoc(doc(alice(), `${L}/repayments/p1`), payment(40_000)));

    const wrong = writeBatch(alice());
    wrong.set(doc(alice(), `${L}/repayments/p1`), payment(40_000));
    wrong.update(doc(alice(), L), { repaidPaise: increment(10_000), updatedAt: serverTimestamp() });
    await assertFails(wrong.commit());

    const right = writeBatch(alice());
    right.set(doc(alice(), `${L}/repayments/p1`), payment(40_000));
    right.update(doc(alice(), L), { repaidPaise: increment(40_000), updatedAt: serverTimestamp() });
    await assertSucceeds(right.commit());
  });

  test('repaying more than is owed is refused', async () => {
    await seed(L, seeded(lending({ repaidPaise: 90_000 })));
    const b = writeBatch(alice());
    b.set(doc(alice(), `${L}/repayments/p1`), payment(20_000));
    b.update(doc(alice(), L), { repaidPaise: increment(20_000), updatedAt: serverTimestamp() });
    await assertFails(b.commit());
  });

  test('deleting a repayment must take its amount off the total', async () => {
    await seed(L, seeded(lending({ repaidPaise: 40_000 })));
    await seed(`${L}/repayments/p1`, seeded(payment(40_000)));
    await assertFails(deleteDoc(doc(alice(), `${L}/repayments/p1`)));
    const b = writeBatch(alice());
    b.delete(doc(alice(), `${L}/repayments/p1`));
    b.update(doc(alice(), L), { repaidPaise: increment(-40_000), updatedAt: serverTimestamp() });
    await assertSucceeds(b.commit());
  });

  test('delete with Undo: a lending and its repayments go and come back together', async () => {
    await seed(L, seeded(lending({ repaidPaise: 40_000 })));
    await seed(`${L}/repayments/p1`, seeded(payment(40_000)));
    const del = writeBatch(alice());
    del.delete(doc(alice(), `${L}/repayments/p1`));
    del.delete(doc(alice(), L));
    await assertSucceeds(del.commit());

    const undo = writeBatch(alice());
    undo.set(doc(alice(), L), lending({ repaidPaise: 40_000 }));
    undo.set(doc(alice(), `${L}/repayments/p1`), payment(40_000));
    await assertSucceeds(undo.commit());
  });
});

describe('paid on behalf: moving the rest to expenses', () => {
  const R = `${WP}/reimbursements/r1`;
  const T = `${WP}/transactions/conv-r1`;
  const moved = () => tx({ source: 'transfer', linkedRecordId: 'r1', amountPaise: 200_000, description: 'Tickets for Meera' });

  beforeEach(async () => { await seed(R, seeded(record({ reimbursedPaise: 100_000 }))); });

  test('the expense and the record change together, or not at all', async () => {
    await assertFails(updateDoc(doc(alice(), R), { convertedPaise: 200_000, linkedExpenseId: 'conv-r1', updatedAt: serverTimestamp() }));
    await assertFails(setDoc(doc(alice(), T), moved()));

    const b = writeBatch(alice());
    b.set(doc(alice(), T), moved());
    b.update(doc(alice(), R), { convertedPaise: 200_000, linkedExpenseId: 'conv-r1', updatedAt: serverTimestamp() });
    await assertSucceeds(b.commit());
  });

  test('the moved amount must match the expense and fit what is outstanding', async () => {
    const mismatch = writeBatch(alice());
    mismatch.set(doc(alice(), T), moved());
    mismatch.update(doc(alice(), R), { convertedPaise: 150_000, linkedExpenseId: 'conv-r1', updatedAt: serverTimestamp() });
    await assertFails(mismatch.commit());

    const tooMuch = writeBatch(alice());
    tooMuch.set(doc(alice(), T), { ...moved(), amountPaise: 250_000 });
    tooMuch.update(doc(alice(), R), { convertedPaise: 250_000, linkedExpenseId: 'conv-r1', updatedAt: serverTimestamp() });
    await assertFails(tooMuch.commit());
  });

  describe('once moved', () => {
    beforeEach(async () => {
      await seed(R, seeded(record({ reimbursedPaise: 100_000, convertedPaise: 200_000, linkedExpenseId: 'conv-r1' })));
      await seed(T, seeded(moved()));
    });

    test('the expense cannot be deleted or resized on its own', async () => {
      await assertFails(deleteDoc(doc(alice(), T)));
      await assertFails(setDoc(doc(alice(), T), { ...moved(), amountPaise: 100_000 }));
    });

    test('its description and category can still be edited', async () => {
      await assertSucceeds(setDoc(doc(alice(), T), { ...moved(), description: 'Concert', categoryId: 'food' }));
    });

    test('undoing the move removes the expense and resets the record together', async () => {
      await assertFails(updateDoc(doc(alice(), R), { convertedPaise: 0, linkedExpenseId: null, updatedAt: serverTimestamp() }));
      const b = writeBatch(alice());
      b.delete(doc(alice(), T));
      b.update(doc(alice(), R), { convertedPaise: 0, linkedExpenseId: null, updatedAt: serverTimestamp() });
      await assertSucceeds(b.commit());
    });

    test('deleting the record takes its expense along, and Undo restores both', async () => {
      const del = writeBatch(alice());
      del.delete(doc(alice(), T));
      del.delete(doc(alice(), R));
      await assertSucceeds(del.commit());

      const undo = writeBatch(alice());
      undo.set(doc(alice(), R), record({ reimbursedPaise: 0, convertedPaise: 200_000, linkedExpenseId: 'conv-r1' }));
      undo.set(doc(alice(), T), moved());
      await assertSucceeds(undo.commit());
    });

    test('no more reimbursements once the rest has been moved', async () => {
      const b = writeBatch(alice());
      b.set(doc(alice(), `${R}/payments/p1`), payment(10_000));
      b.update(doc(alice(), R), { reimbursedPaise: increment(10_000), updatedAt: serverTimestamp() });
      await assertFails(b.commit());
    });
  });
});
