#!/usr/bin/env python3
"""1.8: a local stand-in for Google's Live API (BidiGenerateContent), for the gm test.
Checks the key header, answers setup, answers every 0.5 s of user audio with 0.3 s of 24 kHz
voice, sends a resumption handle, then goAway on the first connection so the client must
resume on a second one with that handle. Writes what it saw to the log file given."""
import asyncio, base64, json, sys, math, struct
import websockets

PORT = int(sys.argv[1]); LOG = sys.argv[2]
conns = 0
ok = 0

def log(*a):
    with open(LOG, 'a') as f: f.write(' '.join(str(x) for x in a) + '\n')

def voice(ms):
    n = 24000 * ms // 1000
    return base64.b64encode(b''.join(struct.pack('<h', int(8000 * math.sin(2 * math.pi * 440 * i / 24000))) for i in range(n))).decode()

async def handler(ws):
    global conns, ok
    conns += 1; me = conns
    key = ws.request.headers.get('x-goog-api-key')
    log('conn', me, 'path', ws.request.path, 'key', key)
    if key != 'TESTKEY':
        await ws.close(1008, 'API key not valid'); return
    ok += 1; first = ok == 1
    got = 0; answered = 0; texts = 0
    async for raw in ws:
        m = json.loads(raw)
        if 'setup' in m:
            s = m['setup']
            log('setup', me, 'model', s.get('model'), 'resume', json.dumps(s.get('sessionResumption')),
                'window', 'contextWindowCompression' in s)
            await ws.send(json.dumps({'setupComplete': {}}))
            await ws.send(json.dumps({'sessionResumptionUpdate': {'newHandle': 'H%d' % me, 'resumable': True}}))
        elif 'realtimeInput' in m:
            ri = m['realtimeInput']
            if 'audio' in ri:
                n = len(base64.b64decode(ri['audio']['data'])) // 2
                if got == 0:
                    log('audio', me, n, 'samples in the first frame')  # 1.9.23: the log now says audio arrived
                got += n
                if got // 8000 > answered:
                    answered += 1
                    await ws.send(json.dumps({'serverContent': {'modelTurn': {'parts': [{'inlineData': {'mimeType': 'audio/pcm;rate=24000', 'data': voice(300)}}]}}}))
                    await ws.send(json.dumps({'serverContent': {'turnComplete': True}}))
                    if first and answered == 2:
                        await ws.send(json.dumps({'goAway': {'timeLeft': '3s'}}))
            elif 'text' in ri:
                texts += 1; log('text', me, ri['text'])
        elif 'clientContent' in m:
            log('clientContent', me, json.dumps(m)[:200])
    log('closed', me, 'samples', got, 'answers', answered)

async def main():
    async with websockets.serve(handler, '127.0.0.1', PORT, max_size=None):
        await asyncio.Future()

asyncio.run(main())
