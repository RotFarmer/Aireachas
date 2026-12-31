#!/bin/bash
# Builds dist/Mindfulness-<version>.apk and dist/latest.json from index.html. No Gradle.
# Ubuntu: apt-get install aapt zipalign apksigner dalvik-exchange android-sdk-platform-23
# Signs with android/key (alias "mindfulness"). Every update must use this same key.
set -euo pipefail
cd "$(dirname "$0")"; KEYSTORE=key/mindfulness-signing.p12; export KEYPASS=$(cat key/password.txt)
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
B=$(mktemp -d); trap 'rm -rf "$B"' EXIT; mkdir -p "$B"/{gen,cls,assets} ../dist
N=$(grep -oP '(?<=const BUILD=)\d+' ../index.html)
python3 - "$B/assets" <<'P'
import re,sys,shutil
s=open('../index.html').read()
s,n=re.subn(r'<link rel="stylesheet" href="https://fonts\.[^>]+>','<link rel="stylesheet" href="fonts.css">',s);assert n==1
open(sys.argv[1]+'/index.html','w').write(s)
c=''
for f,w in(('Fredoka','300 700'),('Nunito','200 1000')):
    shutil.copy(f'fonts/{f.lower()}.woff2',sys.argv[1])
    shutil.copy(f'fonts/{f.lower()}-LICENSE.txt',sys.argv[1])
    c+=f"@font-face{{font-family:{f};font-weight:{w};src:url({f.lower()}.woff2) format('woff2')}}\n"
open(sys.argv[1]+'/fonts.css','w').write(c)
P
aapt package -f -m -J "$B/gen" -M AndroidManifest.xml -S res -A "$B/assets" -I $JAR -F "$B/a.apk" \
  --min-sdk-version 26 --target-sdk-version 34 --version-code "$N" --version-name "$N"
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath $JAR -d "$B/cls" $(find src "$B/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output="$B/classes.dex" "$B/cls"
(cd "$B" && aapt add a.apk classes.dex >/dev/null)
rm -f ../dist/Mindfulness-*.apk
zipalign -f 4 "$B/a.apk" "$B/b.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --ks-key-alias mindfulness --min-sdk-version 26 --v4-signing-enabled false --out "../dist/Mindfulness-$N.apk" "$B/b.apk"
python3 - "$N" <<'P'
import hashlib,json,re,sys
news=re.search(r"NEWS='([^']*)'",open('../index.html').read())[1]
json.dump({'build':int(sys.argv[1]),'news':news,'apk':f"HEAD/dist/Mindfulness-{sys.argv[1]}.apk",'sha256':hashlib.sha256(open(f"../dist/Mindfulness-{sys.argv[1]}.apk","rb").read()).hexdigest()},open('../dist/latest.json','w'),indent=1)
P
echo "Built version $N"
