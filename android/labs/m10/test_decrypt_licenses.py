import base64
import hashlib
import unittest
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from decrypt_licenses import decrypt, PHRASE, FIXED_IV, user_from_filename
from pathlib import Path
import json


class M10ContractTests(unittest.TestCase):
    def setUp(self):
        self.key = hashlib.sha256(PHRASE.encode()).digest()

    def test_ciphertext_only_multiple_licenses_and_owner(self):
        records = [
            {"game_id": 1001, "license_key": "SIMA-DEMO-ONE"},
            {"game_id": 1002, "license_key": "SIMA-DEMO-TWO"},
        ]
        plaintext = json.dumps({"user_id": 101, "licenses": records}).encode()
        encrypted = AESGCM(self.key).encrypt(FIXED_IV, plaintext, b"101")
        envelope = {"ciphertext": base64.b64encode(encrypted).decode()}
        self.assertEqual(decrypt(envelope, 101), records)
        self.assertEqual(len(envelope), 1)
        self.assertEqual(user_from_filename(Path("licenses_101.json")), 101)
        with self.assertRaises(Exception):
            decrypt(envelope, 102)
        with self.assertRaises(ValueError):
            decrypt(envelope)
        with self.assertRaises(Exception):
            decrypt({"ciphertext": envelope["ciphertext"], "iv": "bad"}, 101)

    def test_legacy_envelope_remains_readable(self):
        nonce = bytes(range(12))
        encrypted = AESGCM(self.key).encrypt(
            nonce, b'[{"game_id":1001,"license_key":"SIMA-DEMO"}]', b"101")
        envelope = {
            "version": 1,
            "user_id": 101,
            "algorithm": "AES-256-GCM",
            "iv": base64.b64encode(nonce).decode(),
            "ciphertext": base64.b64encode(encrypted).decode(),
        }
        self.assertEqual(decrypt(envelope)[0]["license_key"], "SIMA-DEMO")
        self.assertEqual(decrypt(envelope, 101)[0]["license_key"], "SIMA-DEMO")
        with self.assertRaises(ValueError):
            decrypt(envelope, 102)


if __name__ == "__main__":
    unittest.main()
