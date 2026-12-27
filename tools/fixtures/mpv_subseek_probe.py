import socket, json, subprocess, time, os
p = subprocess.Popen(["mpv","--no-config","--vo=null","--ao=null","--pause","--idle=yes","--sub-file=probe.srt","--input-ipc-server=/tmp/mpv-subseek-probe.sock","probe.mkv"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
for _ in range(50):
    if os.path.exists("/tmp/mpv-subseek-probe.sock"): break
    time.sleep(0.1)
time.sleep(1)
s=socket.socket(socket.AF_UNIX); s.connect("/tmp/mpv-subseek-probe.sock"); f=s.makefile("rw")
def cmd(*a):
    f.write(json.dumps({"command":list(a)})+"\n"); f.flush()
    while True:
        r=json.loads(f.readline())
        if "error" in r: return r
def pos(): return cmd("get_property","time-pos").get("data")
def test(start, c):
    cmd("seek",start,"absolute+exact"); time.sleep(0.4)
    a=pos(); r=cmd(*c); time.sleep(0.4); b=pos()
    print(f"from {a:.2f} {' '.join(map(str,c))} -> {b:.2f} ({r['error']})")
for start in (3.0, 3.1, 5.0, 7.0, 7.9, 11.0):
    for c in (["sub-seek",-1],["sub-seek",1],["sub-seek",0]):
        test(start,c)
cmd("quit"); p.wait()
