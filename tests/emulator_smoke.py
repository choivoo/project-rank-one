"""Exercise the project's own UI in an Android emulator. Never drive an external game."""
import subprocess, time, xml.etree.ElementTree as ET, re, pathlib, os, sys

def diagnostic_hook(exc_type,value,tb):
    try:
        print('=== Android crash / process diagnostics ===', flush=True)
        print(subprocess.check_output(['adb','logcat','-d','-t','600','AndroidRuntime:E','ActivityTaskManager:W','* :S'.replace(' ','')],text=True,stderr=subprocess.STDOUT),flush=True)
        print(subprocess.check_output(['adb','shell','dumpsys','activity','activities'],text=True,stderr=subprocess.STDOUT)[-12000:],flush=True)
        subprocess.run(['adb','shell','uiautomator','dump','/sdcard/rankone-failure.xml'],check=False)
        print(subprocess.check_output(['adb','shell','cat','/sdcard/rankone-failure.xml'],text=True,stderr=subprocess.STDOUT)[:18000],flush=True)
    except Exception as e: print('diagnostic error:',e,flush=True)
    sys.__excepthook__(exc_type,value,tb)
sys.excepthook=diagnostic_hook
def adb(*a):
 return subprocess.check_output(['adb',*a],text=True,stderr=subprocess.STDOUT)
def ui():
 adb('shell','uiautomator','dump','/sdcard/rankone-smoke.xml')
 return ET.fromstring(adb('shell','cat','/sdcard/rankone-smoke.xml'))
def wait_text(needle,timeout=30):
 end=time.monotonic()+timeout
 while time.monotonic()<end:
  try:
   root=ui()
   matches=[n for n in root.iter('node') if needle in n.get('text','')]
   if matches:return matches[0]
  except (subprocess.CalledProcessError,ET.ParseError):pass
  time.sleep(1)
 raise AssertionError('missing UI text: '+needle)
def tap(needle):
 n=None
 for _ in range(7):
  try:n=wait_text(needle,4);break
  except AssertionError:adb('shell','input','swipe','400','1150','400','400','400')
 if n is None:raise AssertionError('control missing '+needle)
 b=list(map(int,re.findall(r'\d+',n.get('bounds',''))))
 assert len(b)==4 and b[2]>b[0] and b[3]>b[1],needle
 adb('shell','input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2))
apk=pathlib.Path('dist/PROJECT_RANK_ONE_1.0_FINAL.apk')
adb('install','-r',str(apk))
package=os.environ.get('RANKONE_APPLICATION_ID','com.rankone.mobile')
adb('shell','input','keyevent','KEYCODE_WAKEUP')
adb('shell','wm','dismiss-keyguard')
print(adb('shell','am','start','-W','-n',package+'/com.rankone.mobile.MainActivity'),flush=True)
wait_text('RANK ONE',100)
wait_text('도감 레코드')
print('PASS Android install + startup + full catalog load',flush=True)
if package.endswith('.personal'):
 wait_text('개인 파티 사전 등록 완료',30)
 raw=adb('shell','run-as',package,'cat','shared_prefs/rankone.xml')
 saved={x.get('name'):x.text if x.tag=='string' else x.get('value') for x in ET.fromstring(raw)}
 fixture=pathlib.Path('app/src/main/assets/personal-party.tsv').read_text().splitlines()
 assert len(fixture)==6 and saved['personal_party_initialized']=='true'
 for i,line in enumerate(fixture):
  for key,value in zip(('own','stats','moves','ability','item','mega'),line.split('\t')):
   assert (saved.get(key+str(i)) or '')==value, (key,i)
 # Relaunch retains user preferences rather than re-applying the asset.
 adb('shell','am','force-stop',package)
 adb('shell','am','start','-W','-n',package+'/com.rankone.mobile.MainActivity')
 wait_text('개인 파티 사전 등록 완료',30)
 print('PASS bundled preset stored all 36 fields, survives relaunch')
wait_text('전국 외형 참조: 1025 / 1025',30)
print('PASS full visual reference catalog load')
wait_text('공식 타입 심볼 18 / 18',30)
print('PASS all 18 official type icons decoded')
try:
 adb('shell','wm','density','240')
 for width,label in [(540,'Flip'),(720,'일반 스마트폰'),(1050,'Fold'),(1600,'Fold Wide')]:
  adb('shell','wm','size',f'{width}x1600' if width!=720 else '720x1280')
  wait_text(label)
  print('PASS emulated screen width profile',width,label)
finally:
 adb('shell','wm','size','reset');adb('shell','wm','density','reset')
# The emulator intentionally does not install or impersonate the real game.
# One-tap start must handle the missing game without requesting screen capture.
tap('AI 화면 인식 시작 · 게임 자동 실행')
wait_text('포켓몬 챔피언스 앱을 찾을 수 없음',30)
# Dismiss the system-style dialog with Back; substring matching '확인' also matches body text.
adb('shell','input','keyevent','4')
wait_text('게임 + 분석 시작',45)
print('PASS one-tap entry and missing-game safe fallback')
adb('shell','input','keyevent','4')
wait_text('RANK ONE')
tap('한국어 전술 대시보드')
wait_text('추천 행동 · 직접 클릭',30)
wait_text('게임 화면 · 미리보기',30)
print('PASS Korean dashboard UI')
pathlib.Path('artifacts').mkdir(exist_ok=True)
def shot(name):
 data=subprocess.check_output(['adb','exec-out','screencap','-p'])
 assert data.startswith(b'\x89PNG'), 'screenshot not PNG'
 (pathlib.Path('artifacts')/name).write_bytes(data)
shot('dashboard-phone.png')
try:
 adb('shell','wm','density','240')
 adb('shell','wm','size','1600x1000')
 wait_text('상대 / 내 파티 · 확인 정보',40)
 wait_text('추천 행동 · 직접 클릭',40)
 shot('dashboard-fold-wide.png')
 print('PASS wide dashboard responsive layout')
 tap('오프라인 예시')
 wait_text('오프라인 예시 · 실제 게임 아님',30)
 wait_text('선출 추정',45)
 wait_text('유형 추정',30)
 wait_text('도구 후보',30)
 print('PASS six-member opponent role and item candidate HUD')
 # Lower analytics may be below the fold at smaller landscape heights.
 try: wait_text('미해결 ',14)
 except AssertionError:
  adb('shell','input','swipe','350','875','350','440','450')
  wait_text('미해결 ',45)
 def desc_visible(part):
  return any(part in n.get('content-desc','') for n in ui().iter('node'))
 assert desc_visible('스프라이트'),'sprite content descriptions absent'
 assert desc_visible('타입 아이콘'),'type icon content descriptions absent'
 print('PASS offline forecast dashboard: rollout result, conditional selection, sprites and types')
 shot('dashboard-fold-wide-forecast.png')
 tap('오프라인 예시')
finally:
 adb('shell','wm','size','reset');adb('shell','wm','density','reset')
adb('shell','input','keyevent','4')
wait_text('RANK ONE')
# Verify the bundled WebView engine can load before the native smoke.
tap('정밀 배틀 · 520개 기술')
wait_text('정밀 엔진 준비 완료',60)
print('PASS offline WebView engine startup')
adb('shell','input','keyevent','4')
wait_text('RANK ONE')
# Home has direct entry even when tab bar horizontally scrolls.
tap('오프라인 자동 연습')
wait_text('오프라인 전술 연습')
tap('사용자 vs AI 선출')
wait_text('인스턴스',45)
wait_text('내 선출',45)
print('PASS own-app offline instance starts with auto selection')
tap('긴급 정지')
wait_text('STOPPED')
print('PASS offline emergency stop')
print('Physical Fold device and official game OCR remain untested.')
