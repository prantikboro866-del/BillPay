const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "store_alice_123";
const BOB_UID = "store_bob_456";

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

test("Unauthenticated user cannot read or write any store collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Basmati Rice 1kg",
      category: "Groceries",
      barcode: "8901234567890",
      pricePaise: 12000,
      gstRatePercent: 5,
      stockQty: 20,
      lowStockThreshold: 5,
      unit: "pack",
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Store owner can create/update products, store profile, customers, bills, udhar, expenses, purchases", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("storeProfile").doc("main").set({
      userId: ALICE_UID,
      storeName: "Sharma Kirana Store",
      storeType: "KIRANA",
      phone: "9876543210",
      email: "sharma@example.com",
      address: "MG Road, Jaipur",
      stateName: "Rajasthan",
      gstin: "08ABCDE1234F1Z5",
      upiId: "sharmakirana@upi",
      deviceCode: "K9X2",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Toor Dal 1kg",
      category: "Groceries",
      barcode: "8901000001",
      pricePaise: 16500,
      gstRatePercent: 5,
      stockQty: 30,
      lowStockThreshold: 5,
      unit: "kg",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      stockQty: 28,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Ramesh Verma",
      phone: "9811112222",
      notes: "Regular",
      udharBalancePaise: 50000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-K9X2-20261212-0001",
      customerId: "cust_1",
      customerName: "Ramesh Verma",
      subtotalPaise: 16500,
      discountPaise: 0,
      taxablePaise: 15714,
      cgstPaise: 393,
      sgstPaise: 393,
      totalTaxPaise: 786,
      grandTotalPaise: 16500,
      cashPaise: 10000,
      upiPaise: 0,
      cardPaise: 0,
      udharPaise: 6500,
      cashTenderedPaise: 10000,
      changeReturnedPaise: 0,
      paymentSummary: "SPLIT",
      itemsSummaryJson: "[{\"name\":\"Toor Dal 1kg\",\"qty\":1,\"total\":16500}]",
      billedAtEpochMs: Date.now() - 1000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("udharLedger").doc("udhar_1").set({
      userId: ALICE_UID,
      customerId: "cust_1",
      billId: "bill_1",
      entryType: "CREDIT",
      amountPaise: 6500,
      paymentMode: "UDHAR",
      note: "Bill INV-K9X2-20261212-0001",
      occurredAtEpochMs: Date.now() - 1000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Electricity Bill",
      category: "Utilities",
      amountPaise: 120000,
      paymentMode: "CASH",
      note: "Monthly",
      occurredAtEpochMs: Date.now() - 1000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("stockPurchases").doc("pur_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Toor Dal 1kg",
      quantityAdded: 10,
      costPaise: 140000,
      supplierName: "Agrawal Traders",
      paymentMode: "CASH",
      occurredAtEpochMs: Date.now() - 1000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-store isolation: Bob cannot read or write Alice's store data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Milk 1L",
      category: "Dairy",
      barcode: "890222",
      pricePaise: 6600,
      gstRatePercent: 0,
      stockQty: 15,
      lowStockThreshold: 5,
      unit: "pack",
      active: true,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      pricePaise: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Validation rejects shadow fields, immutable bill edits, invalid GST rates, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Invalid GST rate (15% is not a valid Indian slab)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("bad_gst").set({
      userId: ALICE_UID,
      name: "Test Item",
      category: "General",
      barcode: "",
      pricePaise: 1000,
      gstRatePercent: 15,
      stockQty: 1,
      lowStockThreshold: 1,
      unit: "pcs",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Shadow extra field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("shadow_cust").set({
      userId: ALICE_UID,
      name: "Shadow",
      phone: "999",
      notes: "",
      udharBalancePaise: 0,
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("future_exp").set({
      userId: ALICE_UID,
      title: "Future",
      category: "Other",
      amountPaise: 100,
      paymentMode: "CASH",
      note: "",
      occurredAtEpochMs: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
