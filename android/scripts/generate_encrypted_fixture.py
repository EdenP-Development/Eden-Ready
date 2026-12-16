"""Independent synthetic fixture only; NEVER use fixed salt/nonce for real exports."""
import hashlib
import base64
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

def b64(data):
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode()

def sha(data):
    return hashlib.sha256(data).hexdigest()

w = "11111111-1111-4111-8111-111111111111"
p = "22222222-2222-4222-8222-222222222222"
m = p + "|2026-12-15T12:00:00Z|WORKSPACE||"
rows = ["eden-ready-package-v1", m + "|" + sha(m.encode())]
sections = {"workspace": w + "\n" + w + "|RESIDENCE|" + b64(b"Synthetic interop"),
            "plans": "plans-v1", "maps": "maps-v1", "locations": "locations-v1"}
for kind, value in sorted(sections.items()):
    raw = value.encode()
    rows.append(f"{kind}|{len(raw)}|{sha(raw)}|{b64(raw)}")
body = "\n".join(rows).encode()
raw = body + b"\nEND|" + sha(body).encode()
salt, nonce = bytes(range(16)), bytes(range(16, 28))
header = b"eden-ready-encrypted-v1\n" + salt + nonce
key = hashlib.pbkdf2_hmac("sha256", b"synthetic-interop-01", salt, 600000, 32)
encoded = header + AESGCM(key).encrypt(nonce, raw, header)
assert AESGCM(key).decrypt(nonce, encoded[len(header):], header) == raw
assert sha(raw) == "5c27a1eefdf5581445dcd30b4542f6c8ccaf5823ef2635033b4e5e17d431ab62"
assert sha(encoded) == "93b5c36c3c7a5998a735bebe44bcf18df47f95c0161484ebd059b83cbfe5a602"
print(base64.b64encode(encoded).decode())
