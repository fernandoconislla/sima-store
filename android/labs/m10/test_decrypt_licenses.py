import base64
import hashlib
import unittest
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from decrypt_licenses import decrypt, PHRASE

class M10ContractTests(unittest.TestCase):
    def test_contract_and_user_binding(self):
        nonce = bytes(range(12))
        key = hashlib.sha256(PHRASE.encode()).digest()
        plaintext = b'[{"game_id":1001,"license_key":"SIMA-DEMO"}]'
        encrypted = AESGCM(key).encrypt(nonce, plaintext, b'101')
        envelope = {
            'version': 1,
            'user_id': 101,
            'algorithm': 'AES-256-GCM',
            'iv': base64.b64encode(nonce).decode(),
            'ciphertext': base64.b64encode(encrypted).decode(),
        }
        self.assertEqual(decrypt(envelope)[0]['license_key'], 'SIMA-DEMO')
        envelope['user_id'] = 102
        with self.assertRaises(Exception):
            decrypt(envelope)

if __name__ == '__main__': unittest.main()
