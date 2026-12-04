#!/usr/bin/env python3
"""M10 demo: decrypt a SIMA Store license envelope using the recoverable APK passphrase.

Usage: python3 decrypt_licenses.py licenses_101.json
Requires: pip install cryptography
The plaintext is fictional demo material. Run only on authorized lab data.
"""
import base64
import hashlib
import json
import sys
from pathlib import Path
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

PHRASE = "SIMA-Store-Secret-Key"

def decrypt(envelope: dict) -> list:
    if envelope["algorithm"] != "AES-256-GCM" or envelope["version"] != 1:
        raise ValueError("Unexpected format")
    user_id = envelope["user_id"]
    key = hashlib.sha256(PHRASE.encode("utf-8")).digest()
    ciphertext = base64.b64decode(envelope["ciphertext"])
    nonce = base64.b64decode(envelope["iv"])
    data = AESGCM(key).decrypt(nonce, ciphertext, str(user_id).encode("utf-8"))
    return json.loads(data.decode("utf-8"))

if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: decrypt_licenses.py licenses_<user_id>.json")
    rows = decrypt(json.loads(Path(sys.argv[1]).read_text(encoding="utf-8")))
    print(json.dumps(rows, ensure_ascii=False, indent=2))
