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
const ADMIN_EMAIL = "iamadeel707@gmail.com";
const EMP1_UID = "emp_uid_001";
const EMP1_EMAIL = "emp1@drivedispatch.uk";
const EMP2_UID = "emp_uid_002";
const EMP2_EMAIL = "emp2@drivedispatch.uk";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEmployee(overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: EMP1_UID,
    fullName: "Sarah Jenkins",
    email: EMP1_EMAIL,
    phone: "07700 900102",
    area: "BIRMINGHAM",
    transmissionType: "AUTOMATIC",
    vehicleReg: "BH22 LMN",
    active: true,
    dutyStatus: "ONLINE",
    acceptingInquiries: true,
    consentGranted: true,
    shiftStartHour: 8,
    shiftEndHour: 20,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validInquiry(overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    studentName: "Maya Sharma",
    phone: "07700 901001",
    address: "14 Hagley Road",
    postcode: "B16 8AU",
    area: "BIRMINGHAM",
    adminDistrict: "Birmingham",
    notes: "Evening lessons",
    latitude: 52.4738,
    longitude: -1.9265,
    status: "PENDING_ACCEPTANCE",
    urgent: false,
    offeredEmployeeId: "emp_1",
    offeredEmployeeUid: EMP1_UID,
    assignedEmployeeId: "",
    assignedEmployeeUid: "",
    assignedEmployeeName: "",
    distanceKm: 1.2,
    rejectedEmployeeIds: [],
    offerExpiresAtMillis: Date.now() + 300000,
    allocationTimeoutMinutes: 5,
    createdByUid: ADMIN_UID,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("inquiries").get());
  await assertFails(unauth.collection("employees").get());
  await assertFails(unauth.collection("liveLocations").get());
  await assertFails(unauth.collection("inquiries").doc("inq_1").set(validInquiry()));
});

test("Email spoofing attack with unverified admin email is rejected", async () => {
  const spoofed = testEnv.authenticatedContext("attacker_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofed.collection("employees").doc("emp_1").set(validEmployee()));
  await assertFails(spoofed.collection("inquiries").get());
});

test("Verified Admin can create employees, inquiries, live locations, and list all", async () => {
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(admin.collection("employees").doc("emp_1").set(validEmployee()));
  await assertSucceeds(admin.collection("inquiries").doc("inq_1").set(validInquiry()));
  await assertSucceeds(admin.collection("inquiries").get());
  await assertSucceeds(admin.collection("employees").get());

  // Reject ghost field / @DocumentId 'id' inside write body
  await assertFails(
    admin.collection("inquiries").doc("inq_bad").set({
      ...validInquiry(),
      id: "inq_bad",
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    admin.collection("inquiries").doc("inq_future").set(
      validInquiry({ createdAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Employee cannot access other employees' profiles or unassigned student PII", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("employees").doc("emp_1").set(validEmployee());
    await db.collection("employees").doc("emp_2").set(validEmployee({ userId: EMP2_UID, email: EMP2_EMAIL, fullName: "Other Instructor" }));
    await db.collection("inquiries").doc("inq_1").set(validInquiry());
  });

  const emp1 = testEnv.authenticatedContext(EMP1_UID, { email: EMP1_EMAIL, email_verified: true }).firestore();
  const emp2 = testEnv.authenticatedContext(EMP2_UID, { email: EMP2_EMAIL, email_verified: true }).firestore();

  // Scoped queries aligned with Kotlin succeed
  await assertSucceeds(emp1.collection("employees").where("userId", "==", EMP1_UID).get());
  await assertSucceeds(emp1.collection("inquiries").where("offeredEmployeeUid", "==", EMP1_UID).get());

  // Unfiltered queries & cross-employee reads FAIL
  await assertFails(emp1.collection("employees").get());
  await assertFails(emp1.collection("inquiries").get());
  await assertFails(emp2.collection("inquiries").doc("inq_1").get());
  await assertFails(emp2.collection("employees").doc("emp_1").get());

  // Employee cannot create inquiries or self-assign ADMIN role
  await assertFails(emp1.collection("inquiries").doc("inq_emp").set(validInquiry({ createdByUid: EMP1_UID })));
  await assertFails(emp1.collection("users").doc(EMP1_UID).set({
    userId: EMP1_UID,
    email: EMP1_EMAIL,
    displayName: "Emp 1",
    role: "ADMIN",
    createdAt: new Date(Date.now() - 2000),
    updatedAt: new Date(Date.now() - 2000),
  }));
});

test("Employee can accept own offer, complete it, and cannot modify after COMPLETED", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("inquiries").doc("inq_1").set(validInquiry());
  });

  const emp1 = testEnv.authenticatedContext(EMP1_UID, { email: EMP1_EMAIL, email_verified: true }).firestore();
  const emp2 = testEnv.authenticatedContext(EMP2_UID, { email: EMP2_EMAIL, email_verified: true }).firestore();

  // Emp2 cannot hijack Emp1's offer
  await assertFails(emp2.collection("inquiries").doc("inq_1").update({
    status: "ASSIGNED",
    assignedEmployeeId: "emp_2",
    assignedEmployeeUid: EMP2_UID,
    assignedEmployeeName: "Other",
    offeredEmployeeId: "",
    offeredEmployeeUid: "",
    offerExpiresAtMillis: 0,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Emp1 accepts offer atomically
  await assertSucceeds(emp1.collection("inquiries").doc("inq_1").update({
    status: "ASSIGNED",
    assignedEmployeeId: "emp_1",
    assignedEmployeeUid: EMP1_UID,
    assignedEmployeeName: "Sarah Jenkins",
    offeredEmployeeId: "",
    offeredEmployeeUid: "",
    offerExpiresAtMillis: 0,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Emp1 marks completed
  await assertSucceeds(emp1.collection("inquiries").doc("inq_1").update({
    status: "COMPLETED",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Terminal state locking: Emp1 cannot mutate after COMPLETED
  await assertFails(emp1.collection("inquiries").doc("inq_1").update({
    status: "ASSIGNED",
    updatedAt: new Date(Date.now() - 100),
  }));
});

test("Employee can update own live GPS location and reject offer with bounded array", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("inquiries").doc("inq_r").set(validInquiry());
  });
  const emp1 = testEnv.authenticatedContext(EMP1_UID, { email: EMP1_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(emp1.collection("liveLocations").doc("emp_1").set({
    employeeId: "emp_1",
    ownerUid: EMP1_UID,
    fullName: "Sarah Jenkins",
    area: "BIRMINGHAM",
    dutyStatus: "ONLINE",
    latitude: 52.48,
    longitude: -1.90,
    accuracyMeters: 15.0,
    source: "GPS",
    updatedAt: now,
  }));

  // Employee cannot spoof another employee's GPS location
  await assertFails(emp1.collection("liveLocations").doc("emp_2").set({
    employeeId: "emp_2",
    ownerUid: EMP2_UID,
    fullName: "Spoof",
    area: "BIRMINGHAM",
    dutyStatus: "ONLINE",
    latitude: 52.48,
    longitude: -1.90,
    accuracyMeters: 15.0,
    source: "GPS",
    updatedAt: now,
  }));

  // Reject pending offer
  await assertSucceeds(emp1.collection("inquiries").doc("inq_r").update({
    status: "REJECTED",
    offeredEmployeeId: "",
    offeredEmployeeUid: "",
    offerExpiresAtMillis: 0,
    rejectedEmployeeIds: ["emp_1"],
    updatedAt: now,
  }));
});

test("Authenticated users can read/send team chatMessages with strict role & ownership checks", async () => {
  const emp1 = testEnv.authenticatedContext(EMP1_UID, { email: EMP1_EMAIL, email_verified: true }).firestore();
  const emp2 = testEnv.authenticatedContext(EMP2_UID, { email: EMP2_EMAIL, email_verified: true }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  // Unauthenticated cannot read or post
  await assertFails(unauth.collection("chatMessages").where("roomId", "==", "team").get());
  await assertFails(unauth.collection("chatMessages").doc("m_unauth").set({
    roomId: "team", senderUid: EMP1_UID, senderName: "Anon", senderRole: "EMPLOYEE", text: "Hi", createdAt: now,
  }));

  // Employee can send valid EMPLOYEE message and read team room
  await assertSucceeds(emp1.collection("chatMessages").doc("m_emp1").set({
    roomId: "team", senderUid: EMP1_UID, senderName: "Sarah Jenkins", senderRole: "EMPLOYEE", text: "On my way", createdAt: now,
  }));
  await assertSucceeds(emp2.collection("chatMessages").where("roomId", "==", "team").get());

  // Employee cannot spoof ADMIN role or another UID
  await assertFails(emp1.collection("chatMessages").doc("m_spoof").set({
    roomId: "team", senderUid: EMP1_UID, senderName: "Fake Admin", senderRole: "ADMIN", text: "Spoof", createdAt: now,
  }));
  await assertFails(emp1.collection("chatMessages").doc("m_uid").set({
    roomId: "team", senderUid: EMP2_UID, senderName: "Sarah", senderRole: "EMPLOYEE", text: "Spoof UID", createdAt: now,
  }));

  // Admin can send ADMIN message and delete any message; emp2 cannot delete emp1's message
  await assertSucceeds(admin.collection("chatMessages").doc("m_admin").set({
    roomId: "team", senderUid: ADMIN_UID, senderName: "Admin", senderRole: "ADMIN", text: "New lead waiting", createdAt: now,
  }));
  await assertFails(emp2.collection("chatMessages").doc("m_emp1").delete());
  await assertSucceeds(emp1.collection("chatMessages").doc("m_emp1").delete());
  await assertSucceeds(admin.collection("chatMessages").doc("m_admin").delete());
});
