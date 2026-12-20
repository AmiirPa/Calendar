# 12.0.11 item 38: inventory of an APK so before/after can prove nothing was dropped.
import sys, zipfile, sqlite3, tempfile, os, re, json, subprocess
apk = sys.argv[1]; z = zipfile.ZipFile(apk); names = z.namelist(); out = {}
out['apk_bytes'] = os.path.getsize(apk)
out['entries'] = len(names)
out['audio'] = sorted(n for n in names if re.search(r'\.(opus|ogg|mp3|wav|m4a)$', n))
out['fonts'] = sorted(n for n in names if re.search(r'\.(ttf|otf)$', n))
out['assets_by_type'] = {}
for n in names:
    if n.startswith('assets/'): e = n.rsplit('.', 1)[-1].lower() if '.' in n.split('/')[-1] else '(none)'; out['assets_by_type'][e] = out['assets_by_type'].get(e, 0) + 1
rows = {}
for n in names:
    if n.endswith('.sqlite') or n.endswith('.db'):
        t = tempfile.NamedTemporaryFile(delete=False, suffix='.sqlite'); t.write(z.read(n)); t.close()
        c = sqlite3.connect(t.name)
        for (tb,) in c.execute("select name from sqlite_master where type='table'"): rows[f"{n}:{tb}"] = c.execute(f'select count(*) from "{tb}"').fetchone()[0]
        c.close(); os.unlink(t.name)
out['sqlite_rows'] = rows
out['bin_sizes_uncompressed'] = {n: z.getinfo(n).file_size for n in names if n.endswith('.bin') or n.endswith('.njhm')}
aapt = '/workspace/work/tools/sdk-tools/build-tools/aapt2'
x = subprocess.run([aapt, 'dump', 'xmltree', '--file', 'AndroidManifest.xml', apk], capture_output=True, text=True).stdout
out['activity_alias_count'] = x.count('E: activity-alias')
out['receivers'] = x.count('E: receiver'); out['services'] = x.count('E: service')
out['appwidget_receivers'] = x.count('android.appwidget.provider')
out['stored_entries'] = sum(1 for i in z.infolist() if i.compress_type == 0)
json.dump(out, sys.stdout, ensure_ascii=False, indent=1)
