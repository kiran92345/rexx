// Firestore Rules Emulator Test Suite
// Run with: firebase emulators:exec --only firestore "node firebase/tests/firestore.rules.test.mjs"
import { readFileSync } from 'node:fs';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, deleteDoc } from 'firebase/firestore';

const testEnv = await initializeTestEnvironment({
  projectId: 'rexx-agent-test',
  firestore: {
    rules: readFileSync('firebase/firestore.rules', 'utf8'),
  },
});

const validSettings = {
  primaryLanguage: 'te-IN',
  activationMode: 'FLOATING_BUTTON',
  speechRate: 1.0,
  speechPitch: 1.0,
  themeMode: 'DARK',
  reduceMotion: false,
  visualQualityMode: 'AUTO',
  manualCity: 'Hyderabad',
  updatedAtEpochMs: Date.now(),
};

const validRoutine = {
  id: 'r1',
  name: 'Morning',
  triggerPhrase: 'Good morning Rex',
  languageTag: 'en-IN',
  stepsJson: '[{"id":"s1","label":"Torch off","commandPreview":"flashlight.off"}]',
  isEnabled: true,
  updatedAtEpochMs: Date.now(),
};

try {
  const alice = testEnv.authenticatedContext('alice').firestore();
  const bob = testEnv.authenticatedContext('bob').firestore();
  const anon = testEnv.unauthenticatedContext().firestore();

  // Owner can write & read own settings
  await assertSucceeds(setDoc(doc(alice, 'users/alice/settings/preferences'), validSettings));
  await assertSucceeds(getDoc(doc(alice, 'users/alice/settings/preferences')));

  // Cross-user and unauthenticated access denied
  await assertFails(getDoc(doc(bob, 'users/alice/settings/preferences')));
  await assertFails(setDoc(doc(bob, 'users/alice/settings/preferences'), validSettings));
  await assertFails(getDoc(doc(anon, 'users/alice/settings/preferences')));

  // Invalid schema / extra PII fields denied
  await assertFails(
    setDoc(doc(alice, 'users/alice/settings/preferences'), { ...validSettings, transcript: 'secret' })
  );
  await assertFails(
    setDoc(doc(alice, 'users/alice/settings/preferences'), { ...validSettings, speechRate: 9.0 })
  );

  // Routine ownership & schema checks
  await assertSucceeds(setDoc(doc(alice, 'users/alice/routines/r1'), validRoutine));
  await assertFails(setDoc(doc(alice, 'users/alice/routines/wrongId'), validRoutine));
  await assertFails(getDoc(doc(bob, 'users/alice/routines/r1')));

  // Disallowed collections (history / contacts / audio) denied even for owner
  await assertFails(setDoc(doc(alice, 'users/alice/history/h1'), { text: 'hello' }));
  await assertFails(setDoc(doc(alice, 'users/alice/audio/a1'), { pcm: '00' }));

  // Owner can delete own data on account deletion
  await assertSucceeds(deleteDoc(doc(alice, 'users/alice/routines/r1')));
  await assertSucceeds(deleteDoc(doc(alice, 'users/alice/settings/preferences')));
  await assertSucceeds(deleteDoc(doc(alice, 'users/alice')));

  console.log('ALL FIRESTORE RULES TESTS PASSED');
} finally {
  await testEnv.cleanup();
}
