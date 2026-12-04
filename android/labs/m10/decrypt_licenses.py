#!/usr/bin/env python3
"""M10 lab: decrypt SIMA Store licenses using the recoverable APK passphrase and IV.

Usage: python3 decrypt_licenses.py licenses_101.json
       python3 decrypt_licenses.py my_snapshot.json --user-id 101
Requires: pip install cryptography
"""
import argparse
import base64
import hashlib
import json
import re
from pathlib import Path
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

PHRASE = "SIMA-Store-Secret-Key"
FIXED_IV = b"000000000000"


def decrypt(envelope: dict, user_id: int | None = None) -> list:
    """Return the list of fictional licenses, validating the account identity."""
    if not isinstance(envelope, dict) or "ciphertext" not in envelope:
        raise ValueError("Missing ciphertext")
    legacy = any(field in envelope for field in ("version", "algorithm", "iv", "user_id"))
    if legacy:
        if (envelope.get("version") != 1 or
                envelope.get("algorithm") != "AES-256-GCM"):
            raise ValueError("Unexpected legacy format")
        stored_user = envelope["user_id"]
        if user_id is not None and stored_user != user_id:
            raise ValueError("User ID mismatch")
        user_id = stored_user
        nonce = base64.b64decode(envelope["iv"], validate=True)
    else:
        if set(envelope) != {"ciphertext"}:
            raise ValueError("Unexpected envelope fields")
        if user_id is None:
            raise ValueError("Supply user_id from the filename or --user-id")
        nonce = FIXED_IV
    if not isinstance(user_id, int) or user_id <= 0:
        raise ValueError("Invalid user ID")
    key = hashlib.sha256(PHRASE.encode("utf-8")).digest()
    ciphertext = base64.b64decode(envelope["ciphertext"], validate=True)
    plaintext = AESGCM(key).decrypt(nonce, ciphertext, str(user_id).encode("utf-8"))
    payload = json.loads(plaintext.decode("utf-8"))
    if isinstance(payload, list):
        if not legacy:
            raise ValueError("Invalid current payload")
        return payload
    if not isinstance(payload, dict) or payload.get("user_id") != user_id:
        raise ValueError("Wrong decrypted license owner")
    licenses = payload.get("licenses")
    if not isinstance(licenses, list):
        raise ValueError("Missing licenses")
    return licenses


def user_from_filename(path: Path) -> int | None:
    match = re.fullmatch(r"licenses_(\d+)\.json", path.name)
    return int(match.group(1)) if match else None


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path)
    parser.add_argument("--user-id", type=int, default=None,
                        help="Account ID needed as AES-GCM associated data")
    args = parser.parse_args()
    envelope = json.loads(args.file.read_text(encoding="utf-8"))
    user_id = args.user_id if args.user_id is not None else user_from_filename(args.file)
    rows = decrypt(envelope, user_id)
    print(json.dumps(rows, ensure_ascii=False, indent=2))
