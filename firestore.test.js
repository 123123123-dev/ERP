const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_erp_owner_123";
const BOB_UID = "bob_other_tenant_456";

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

const pastTs = () => new Date(Date.now() - 5000);
const futureTs = () => new Date(Date.now() + 60000);

test("Unauthenticated user cannot read or write any workspace or subcollection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      sku: "SKU-001",
      barcode: "890123456001",
      name: "Thermal Printer",
      category: "Hardware",
      branchId: "branch_hq",
      batchNumber: "B-2026-01",
      expiryEpochMs: 0,
      quantityOnHand: 15,
      costPrice: 12000,
      unitPrice: 18500,
      avgDailySales: 1.5,
      leadTimeDays: 5,
      safetyStock: 4,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
});

test("Cross-tenant isolation: Bob cannot read or mutate Alice's ERP records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      companyName: "NexusCore Corp",
      tagline: "Enterprise Operations",
      currency: "PKR",
      defaultTaxRate: 17.0,
      activeBranchId: "branch_hq",
      seeded: true,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ companyName: "Hijacked", updatedAt: pastTs() })
  );
});

test("WorkspaceSettings & Branch create, partial update, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      companyName: "NexusCore Enterprise",
      tagline: "Precision Operations",
      currency: "PKR",
      defaultTaxRate: 17.0,
      activeBranchId: "ALL",
      seeded: true,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );

  await assertSucceeds(
    settingsRef.update({
      currency: "USD",
      defaultTaxRate: 10.0,
      updatedAt: pastTs(),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    settingsRef.update({
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("branches").doc("br_1").set({
      userId: ALICE_UID,
      name: "Head Office",
      code: "HQ-LHE",
      city: "Lahore",
      address: "Gulberg III",
      phone: "+92-300-1112233",
      active: true,
      ghostField: "hack",
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
});

test("Product rejects negative stock, @DocumentId id field, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const prodCol = aliceDb.collection("users").doc(ALICE_UID).collection("products");

  await assertSucceeds(
    prodCol.doc("prod_1").set({
      userId: ALICE_UID,
      sku: "NC-101",
      barcode: "896100100101",
      name: "Enterprise Barcode Scanner",
      category: "Hardware",
      branchId: "br_hq",
      batchNumber: "LOT-A1",
      expiryEpochMs: 0,
      quantityOnHand: 25,
      costPrice: 8500,
      unitPrice: 14000,
      avgDailySales: 2.0,
      leadTimeDays: 7,
      safetyStock: 5,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );

  // Negative stock rejected
  await assertFails(
    prodCol.doc("prod_1").update({
      quantityOnHand: -1,
      updatedAt: pastTs(),
    })
  );

  // @DocumentId `id` field in map rejected
  await assertFails(
    prodCol.doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      sku: "NC-102",
      barcode: "896100100102",
      name: "Receipt Paper Roll",
      category: "Consumables",
      branchId: "br_hq",
      batchNumber: "LOT-A2",
      expiryEpochMs: 0,
      quantityOnHand: 100,
      costPrice: 120,
      unitPrice: 250,
      avgDailySales: 5.0,
      leadTimeDays: 3,
      safetyStock: 20,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );

  // Future timestamp rejected
  await assertFails(
    prodCol.doc("prod_3").set({
      userId: ALICE_UID,
      sku: "NC-103",
      barcode: "896100100103",
      name: "POS Terminal",
      category: "Hardware",
      branchId: "br_hq",
      batchNumber: "LOT-A3",
      expiryEpochMs: 0,
      quantityOnHand: 5,
      costPrice: 40000,
      unitPrice: 55000,
      avgDailySales: 0.5,
      leadTimeDays: 10,
      safetyStock: 2,
      createdAt: futureTs(),
      updatedAt: futureTs(),
    })
  );
});

test("Invoice enforces terminal PAID state lock and LedgerEntry/AuditLog are append-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const invRef = aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1");

  await assertSucceeds(
    invRef.set({
      userId: ALICE_UID,
      invoiceNumber: "INV-1001",
      customerId: "cust_1",
      customerName: "Apex Traders",
      customerPhone: "+923001234567",
      branchId: "br_hq",
      invoiceType: "B2B",
      status: "UNPAID",
      paymentMethod: "CREDIT",
      cashAmount: 0,
      cardAmount: 0,
      bankAmount: 0,
      subtotal: 10000,
      discountAmount: 0,
      taxRate: 17,
      taxAmount: 1700,
      totalAmount: 11700,
      paidAmount: 0,
      staffId: "staff_1",
      notes: "Net 15",
      items: [{ productId: "prod_1", sku: "NC-101", name: "Scanner", quantity: 1, unitPrice: 10000, costPrice: 6000, lineTotal: 10000 }],
      dueEpochMs: Date.now() + 86400000,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );

  // Transition UNPAID -> PAID succeeds
  await assertSucceeds(
    invRef.update({
      status: "PAID",
      paymentMethod: "BANK_TRANSFER",
      bankAmount: 11700,
      paidAmount: 11700,
      updatedAt: pastTs(),
    })
  );

  // Further mutation after PAID fails (Terminal State Locking)
  await assertFails(
    invRef.update({
      status: "UNPAID",
      paidAmount: 0,
      updatedAt: pastTs(),
    })
  );

  // Ledger entry create succeeds, update/delete fail
  const ledgerRef = aliceDb.collection("users").doc(ALICE_UID).collection("ledgerEntries").doc("le_1");
  await assertSucceeds(
    ledgerRef.set({
      userId: ALICE_UID,
      entryNumber: "JE-1001",
      referenceId: "inv_1",
      referenceType: "INVOICE",
      branchId: "br_hq",
      accountCode: "1010",
      accountName: "Cash & Bank",
      accountType: "ASSET",
      debit: 11700,
      credit: 0,
      memo: "Invoice INV-1001 settled",
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
  await assertFails(ledgerRef.update({ debit: 0, updatedAt: pastTs() }));
  await assertFails(ledgerRef.delete());

  // AuditLog create succeeds, update/delete fail
  const auditRef = aliceDb.collection("users").doc(ALICE_UID).collection("auditLogs").doc("aud_1");
  await assertSucceeds(
    auditRef.set({
      userId: ALICE_UID,
      action: "INVOICE_SETTLED",
      entityType: "INVOICE",
      entityId: "inv_1",
      actorRole: "OWNER",
      actorEmail: "owner@nexuscore.io",
      branchId: "br_hq",
      summary: "Settled INV-1001",
      deltaAmount: 11700,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
  await assertFails(auditRef.update({ summary: "Tampered", updatedAt: pastTs() }));
  await assertFails(auditRef.delete());
});
