import asyncio, ssl, sys, os
from aiosmtpd.controller import Controller
from aiosmtpd.smtp import AuthResult, LoginPassword

OUT = sys.argv[1]

class H:
    async def handle_DATA(self, server, session, envelope):
        n = len(os.listdir(OUT))
        with open(os.path.join(OUT, f"msg{n}.eml"), "wb") as f:
            f.write(envelope.original_content or envelope.content)
        with open(os.path.join(OUT, f"msg{n}.env"), "w") as f:
            f.write(f"from={envelope.mail_from} to={envelope.rcpt_tos} auth={session.auth_data}\n")
        return "250 OK"

def auth(server, session, envelope, mechanism, auth_data):
    ok = isinstance(auth_data, LoginPassword) and auth_data.login == b"bot@example.com" and auth_data.password == b"apppass"
    return AuthResult(success=ok, handled=False)

ctx = ssl.create_default_context(ssl.Purpose.CLIENT_AUTH)
ctx.load_cert_chain("/tmp/mt/cert.pem", "/tmp/mt/key.pem")
# STARTTLS on 587
c1 = Controller(H(), hostname="127.0.0.1", port=587, tls_context=ctx, require_starttls=True, authenticator=auth, auth_require_tls=True)
# SSL straight away on 4650
c2 = Controller(H(), hostname="127.0.0.1", port=4650, ssl_context=ctx, authenticator=auth, auth_require_tls=False)
c1.start(); c2.start()
print("ready", flush=True)
asyncio.get_event_loop().run_forever() if False else __import__("time").sleep(100000)
