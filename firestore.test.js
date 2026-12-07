const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "apk889624@gmail.com";
const SECOND_ADMIN_UID = "admin_uid_002";
const EMP_UID = "emp_uid_001";
const EMP_TWO_UID = "emp_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function empContext(uid = EMP_UID) {
  return testEnv.authenticatedContext(uid, {
    email: `${uid}@example.com`,
    email_verified: true,
  });
}

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("employees").get());
  await assertFails(unauthDb.collection("retailers").get());
  await assertFails(unauthDb.collection("attendance").get());
  await assertFails(unauthDb.collection("transactions").get());
  await assertFails(unauthDb.collection("tasks").get());
  await assertFails(unauthDb.collection("notifications").get());
  await assertFails(unauthDb.collection("admins").doc(ADMIN_UID).get());
});

test("Spoofed admin with email_verified=false is denied", async () => {
  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(spoofDb.collection("employees").get());
  await assertFails(
    spoofDb.collection("employees").doc("emp_1").set({
      employeeCode: "RPB-1001",
      name: "Spoof Emp",
      email: "emp@airtel.local",
      phone: "9876543210",
      territory: "North",
      role: "FIELD_EXECUTIVE",
      active: true,
      locationConsentGranted: true,
      monthlySalesTarget: 50000,
      monthlyRechargeTarget: 25000,
      createdBy: "spoof_uid",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Admin CRUD on employees, retailers, attendance, transactions, tasks, and notifications", async () => {
  const db = adminContext().firestore();
  const ts = pastDate(10000);

  // Admin bootstrap
  await assertSucceeds(
    db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Main Admin",
      role: "SUPER_ADMIN",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create Employee (NO @DocumentId `id` key)
  await assertSucceeds(
    db.collection("employees").doc("emp_1").set({
      uid: EMP_UID,
      employeeCode: "RPB-1001",
      name: "Rahul Sharma",
      email: "rahul@rpboy.in",
      phone: "9876543210",
      territory: "Zone A",
      role: "FIELD_EXECUTIVE",
      active: true,
      locationConsentGranted: true,
      monthlySalesTarget: 100000,
      monthlyRechargeTarget: 50000,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject Employee creation with extra @DocumentId `id` field or ghost field
  await assertFails(
    db.collection("employees").doc("emp_bad").set({
      id: "emp_bad",
      employeeCode: "RPB-1002",
      name: "Bad Emp",
      email: "bad@rpboy.in",
      phone: "9876543211",
      territory: "Zone B",
      role: "FIELD_EXECUTIVE",
      active: true,
      locationConsentGranted: false,
      monthlySalesTarget: 1000,
      monthlyRechargeTarget: 1000,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update employee (toggle active + passwordResetRequestedAt)
  await assertSucceeds(
    db.collection("employees").doc("emp_1").update({
      active: false,
      passwordResetRequestedAt: pastDate(2000),
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt modification on update
  await assertFails(
    db.collection("employees").doc("emp_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Create Retailer assigned to emp_1
  await assertSucceeds(
    db.collection("retailers").doc("ret_1").set({
      name: "Shree Telecom",
      mobileNumber: "9811122233",
      address: "MG Road, Shop 12",
      outletCode: "OUT-01",
      assignedEmployeeId: "emp_1",
      assignedEmployeeName: "Rahul Sharma",
      assignedEmployeeUid: EMP_UID,
      active: true,
      totalSalesAmount: 0,
      totalRechargeAmount: 0,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create Attendance record
  await assertSucceeds(
    db.collection("attendance").doc("att_1").set({
      employeeId: "emp_1",
      employeeCode: "RPB-1001",
      employeeName: "Rahul Sharma",
      employeeUid: EMP_UID,
      dateKey: "2026-12-07",
      status: "PRESENT",
      checkInTime: ts,
      checkInLat: 28.6139,
      checkInLng: 77.2090,
      checkInAddress: "Connaught Place",
      locationConsentVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create Transaction
  await assertSucceeds(
    db.collection("transactions").doc("txn_1").set({
      type: "RECHARGE",
      category: "Prepaid Recharge",
      amount: 2500,
      commission: 75,
      employeeId: "emp_1",
      employeeName: "Rahul Sharma",
      employeeUid: EMP_UID,
      retailerId: "ret_1",
      retailerName: "Shree Telecom",
      referenceNumber: "REF-88412",
      dateKey: "2026-12-07",
      status: "COMPLETED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create Task
  await assertSucceeds(
    db.collection("tasks").doc("task_1").set({
      title: "Collect daily POS settlement",
      description: "Visit Shree Telecom before 5 PM",
      assignedEmployeeId: "emp_1",
      assignedEmployeeName: "Rahul Sharma",
      assignedEmployeeUid: EMP_UID,
      retailerId: "ret_1",
      retailerName: "Shree Telecom",
      priority: "HIGH",
      status: "PENDING",
      dueDateKey: "2026-12-08",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create Notification
  await assertSucceeds(
    db.collection("notifications").doc("notif_1").set({
      title: "Evening Target Sync",
      message: "Please submit all recharge slips by 6 PM.",
      targetType: "ALL",
      fcmTopic: "all_employees",
      deliveryStatus: "SENT",
      readByUids: [],
      sentBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin list queries succeed
  await assertSucceeds(db.collection("employees").get());
  await assertSucceeds(db.collection("retailers").get());
  await assertSucceeds(db.collection("attendance").get());
  await assertSucceeds(db.collection("transactions").get());
  await assertSucceeds(db.collection("tasks").get());
  await assertSucceeds(db.collection("notifications").get());
});

test("Employee permissions isolation and cross-user denial", async () => {
  const adminDb = adminContext().firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    adminDb.collection("employees").doc("emp_1").set({
      uid: EMP_UID,
      employeeCode: "RPB-1001",
      name: "Rahul Sharma",
      email: "rahul@rpboy.in",
      phone: "9876543210",
      territory: "Zone A",
      role: "FIELD_EXECUTIVE",
      active: true,
      locationConsentGranted: true,
      monthlySalesTarget: 100000,
      monthlyRechargeTarget: 50000,
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("tasks").doc("task_1").set({
      title: "Visit Outlet",
      description: "Check stock",
      assignedEmployeeId: "emp_1",
      assignedEmployeeName: "Rahul Sharma",
      assignedEmployeeUid: EMP_UID,
      priority: "MEDIUM",
      status: "PENDING",
      dueDateKey: "2026-12-08",
      createdBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const emp1Db = empContext(EMP_UID).firestore();
  const emp2Db = empContext(EMP_TWO_UID).firestore();

  // Filtered query by own uid succeeds; unfiltered list fails for non-admin
  await assertSucceeds(emp1Db.collection("employees").where("uid", "==", EMP_UID).get());
  await assertFails(emp1Db.collection("employees").get());
  await assertFails(emp2Db.collection("employees").doc("emp_1").get());

  // Employee cannot escalate role or delete employee
  await assertFails(
    emp1Db.collection("employees").doc("emp_1").update({
      role: "SUPERVISOR",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(emp1Db.collection("employees").doc("emp_1").delete());

  // Employee can mark their own task COMPLETED, then cannot mutate once completed
  await assertSucceeds(
    emp1Db.collection("tasks").doc("task_1").update({
      status: "COMPLETED",
      completedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    emp1Db.collection("tasks").doc("task_1").update({
      status: "PENDING",
      updatedAt: pastDate(500),
    })
  );
  // Emp 2 cannot read Emp 1's task
  await assertFails(emp2Db.collection("tasks").doc("task_1").get());
});

test("Rejects future client-spoofed timestamps", async () => {
  const db = adminContext().firestore();
  const future = new Date(Date.now() + 120000);
  await assertFails(
    db.collection("employees").doc("emp_future").set({
      employeeCode: "RPB-9999",
      name: "Future Emp",
      email: "future@rpboy.in",
      phone: "9876543219",
      territory: "Zone Z",
      role: "FIELD_EXECUTIVE",
      active: true,
      locationConsentGranted: false,
      monthlySalesTarget: 10000,
      monthlyRechargeTarget: 5000,
      createdBy: ADMIN_UID,
      createdAt: future,
      updatedAt: future,
    })
  );
});
