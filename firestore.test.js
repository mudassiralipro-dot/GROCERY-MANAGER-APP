const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_owner";
const BOB_UID = "bob_other_owner";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any shop data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Milk",
      category: "Dairy",
      purchasePrice: 2.0,
      sellingPrice: 3.0,
      quantity: 10,
      unit: "L",
      lowStockThreshold: 3,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete shop profile and products", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 500);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      shopName: "Fresh Mart",
      currencySymbol: "$",
      defaultLowStockThreshold: 5,
      taxRatePercent: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      shopName: "Fresh Mart Plus",
      phone: "555-0100",
      updatedAt: now,
    })
  );

  // Listing /users is denied
  await assertFails(alice.collection("users").get());

  // Product create (no @DocumentId id key)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Organic Whole Milk",
      category: "Dairy",
      purchasePrice: 2.5,
      sellingPrice: 4.0,
      quantity: 20,
      unit: "L",
      lowStockThreshold: 5,
      barcode: "8901234567890",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial stock update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      quantity: 17,
      updatedAt: now,
    })
  );

  // Empty/non-empty list query succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("products").get()
  );

  // Reject ghost field / id field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Bad",
      category: "Dairy",
      purchasePrice: 1,
      sellingPrice: 2,
      quantity: 5,
      unit: "pcs",
      lowStockThreshold: 2,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("products").doc("prod_3").set({
      userId: ALICE_UID,
      name: "Future",
      category: "Dairy",
      purchasePrice: 1,
      sellingPrice: 2,
      quantity: 5,
      unit: "pcs",
      lowStockThreshold: 2,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
});

test("Cross-user isolation blocks Bob from accessing Alice's collections", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Jane",
      phone: "555-1234",
      totalPurchases: 100,
      purchaseCount: 2,
      outstandingBalance: 15,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      outstandingBalance: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Sales, expenses, customers, suppliers, supplierTransactions, and stockMovements validations", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Sale
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("sales").doc("sale_1").set({
      userId: ALICE_UID,
      receiptNumber: "INV-1001",
      items: [
        {
          productId: "prod_1",
          productName: "Milk",
          unit: "L",
          quantity: 2,
          unitPrice: 4.0,
          costPrice: 2.5,
          lineTotal: 8.0,
          lineProfit: 3.0,
        },
      ],
      subtotal: 8.0,
      discountAmount: 0.5,
      taxAmount: 0.0,
      totalAmount: 7.5,
      totalCost: 5.0,
      totalProfit: 2.5,
      amountPaid: 7.5,
      balanceDue: 0.0,
      paymentMethod: "CASH",
      saleDateEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Expense
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Electric Bill",
      category: "UTILITIES",
      amount: 120.0,
      paymentMethod: "BANK",
      expenseDateEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject zero or negative expense
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_bad").set({
      userId: ALICE_UID,
      title: "Bad Expense",
      category: "OTHER",
      amount: 0,
      paymentMethod: "CASH",
      expenseDateEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Supplier & transaction
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_1").set({
      userId: ALICE_UID,
      name: "Valley Farms",
      phone: "555-8888",
      totalPurchased: 500,
      totalPaid: 300,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("supplierTransactions").doc("tx_1").set({
      userId: ALICE_UID,
      supplierId: "sup_1",
      supplierName: "Valley Farms",
      txType: "PAYMENT",
      amount: 200,
      description: "Invoice settlement",
      txDateEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Stock movement create allowed, update forbidden
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("stockMovements").doc("mov_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Milk",
      changeQty: -2,
      previousQty: 20,
      newQty: 18,
      reason: "SALE",
      reference: "INV-1001",
      movementDateEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("stockMovements").doc("mov_1").update({
      newQty: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
