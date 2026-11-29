#!/usr/bin/env python3
"""Opt-in emulator verification. Creates and deletes one temporary Firebase test user."""
import argparse, json, os, re, subprocess, time
from pathlib import Path
import xml.etree.ElementTree as ET

PKG='edu.uph.learn.taskreminder'
p=argparse.ArgumentParser(description=__doc__)
p.add_argument('--serial',required=True)
p.add_argument('--adb',default=os.environ.get('ANDROID_HOME',str(Path.home()/'Library/Android/sdk'))+'/platform-tools/adb')
p.add_argument('--phase',choices=['all','permissions','snooze','closed','reboot','doze'],default='all')
p.add_argument('--output',type=Path,default=Path('/tmp/task-reminder-device-results'))
a=p.parse_args();a.output.mkdir(parents=True,exist_ok=True)

def adb(*args,check=True,timeout=120):
 r=subprocess.run([a.adb,'-s',a.serial,*map(str,args)],capture_output=True,text=True,timeout=timeout)
 if check and r.returncode:raise RuntimeError(r.stderr+r.stdout)
 return r.stdout.strip()
def sh(*args,**kw):return adb('shell',*args,**kw)
def until(f,seconds=90):
 end=time.monotonic()+seconds
 while time.monotonic()<end:
  result=f()
  if result:return result
  time.sleep(1)
 raise AssertionError('Timed out waiting for device condition')
def pref(name):
 raw=adb('exec-out','run-as',PKG,'cat',f'shared_prefs/{name}.xml',check=False)
 try:
  root=ET.fromstring(raw)
  return {e.attrib['name']: e.text if e.tag=='string' else int(e.attrib['value']) for e in root if e.tag in ['string','long','int']}
 except ET.ParseError:return {}
def instrument(cls,method,**args):
 cmd=['am','instrument','-w','-e','deviceScenarios','true','-e','class',f'{PKG}.{cls}#{method}']
 for k,v in args.items():cmd+=['-e',k,str(v)]
 out=sh(*cmd,f'{PKG}.test/androidx.test.runner.AndroidJUnitRunner',timeout=150)
 label=method+'-'+args.get('scenario','test')
 (a.output/(label+'.txt')).write_text(out)
 assert 'OK (1 test)' in out,out
 print('PASS',label,flush=True)
def close_process():
 sh('am','start','-a','android.intent.action.MAIN','-c','android.intent.category.HOME')
 pid=sh('pidof',PKG,check=False)
 if pid:
  assert re.fullmatch(r'\d+( \d+)*',pid),pid
  sh('run-as',PKG,'kill','-9',*pid.split(),check=False)
 until(lambda:not sh('pidof',PKG,check=False),10)
def observe_delivery():
 f=pref('background_reminder_fixture');key=f"{f['owner']}/{f['id']}"
 until(lambda:pref('delivered_reminders').get(key)==f['original'],180)
 keys=sh('cmd','notification','list')
 assert key in keys,'Receiver recorded delivery but notification is missing: '+keys
 (a.output/(f['scenario']+'-delivery.json')).write_text(json.dumps({'scenario':f['scenario'],'expected_trigger':f['delivery'],'observed_at':int(time.time()*1000),'notification_key':key},indent=2))
 print('PASS actual AlarmManager delivery:',f['scenario'],flush=True)
def reset_notification():
 sh('pm','revoke',PKG,'android.permission.POST_NOTIFICATIONS',check=False)
 sh('pm','clear-permission-flags',PKG,'android.permission.POST_NOTIFICATIONS','user-set','user-fixed')

def permission_tests():
 for method in ['denyThenGrantNotificationPermission','permanentDenialOffersAndroidSettings']:
  reset_notification();instrument('ReminderPermissionDialogTest',method)
 sh('pm','grant',PKG,'android.permission.POST_NOTIFICATIONS')
 sh('appops','set',PKG,'SCHEDULE_EXACT_ALARM','deny')
 instrument('ReminderPermissionDialogTest','allowPreciseRemindersInSystemSettings')

def scenario(name):
 sh('dumpsys','deviceidle','unforce')
 sh('dumpsys','battery','reset')
 sh('input','keyevent','KEYCODE_WAKEUP');sh('input','keyevent','KEYCODE_MENU')
 until(lambda:sh('dumpsys','deviceidle','get','deep')=='ACTIVE',10)
 sh('pm','grant',PKG,'android.permission.POST_NOTIFICATIONS')
 sh('appops','set',PKG,'SCHEDULE_EXACT_ALARM','allow')
 instrument('ReminderBackgroundScenarioTest','prepareReminder',scenario=name,delaySeconds=120 if name=='reboot' else 25)
 f=pref('background_reminder_fixture')
 print('Closing app process for '+name,flush=True)
 close_process()
 if name=='snooze':
  sh('am','start','-W','-n',PKG+'/.MainActivity')
  time.sleep(5)
  assert pref('scheduled_reminders').get('snooze:'+f"{f['owner']}/{f['id']}")==f['delivery'],'Snooze was lost during real process restart'
  print('PASS snooze after process restart',flush=True)
 elif name=='reboot':
  adb('reboot')
  time.sleep(3)
  until(lambda:sh('getprop','sys.boot_completed',check=False)=='1',120)
  sh('input','keyevent','KEYCODE_WAKEUP');sh('input','keyevent','KEYCODE_MENU')
  observe_delivery()
 elif name=='doze':
  sh('dumpsys','battery','unplug');sh('input','keyevent','KEYCODE_SLEEP')
  sh('dumpsys','deviceidle','force-idle','deep')
  state=sh('dumpsys','deviceidle','get','deep')
  assert state=='IDLE',state
  print('Confirmed deep Doze IDLE',flush=True)
  observe_delivery()
  state=sh('dumpsys','deviceidle','get','deep')
  assert state=='IDLE','Device left Doze during test: '+state
 else:observe_delivery()

assert a.serial.startswith('emulator-'),'Only test emulators are supported'
assert sh('getprop','ro.hardware') in ['ranchu','goldfish']
initial=sh('dumpsys','package',PKG)
initial_grant='android.permission.POST_NOTIFICATIONS: granted=true' in initial
initial_op=sh('appops','get',PKG,'SCHEDULE_EXACT_ALARM')
m=re.search(r'SCHEDULE_EXACT_ALARM: (\w+)',initial_op);initial_op=m.group(1) if m else 'default'
try:
 if a.phase in ['all','permissions']:permission_tests()
 if a.phase=='all':
  for name in ['snooze','doze','closed','reboot']:scenario(name)
 elif a.phase!='permissions':scenario(a.phase)
finally:
 sh('dumpsys','deviceidle','unforce',check=False);sh('dumpsys','battery','reset',check=False)
 sh('input','keyevent','KEYCODE_WAKEUP',check=False);sh('input','keyevent','KEYCODE_MENU',check=False)
 try:
  if pref('background_reminder_fixture').get('owner'):instrument('ReminderBackgroundScenarioTest','cleanup')
 finally:
  sh('appops','set',PKG,'SCHEDULE_EXACT_ALARM',initial_op,check=False)
  if initial_grant:sh('pm','grant',PKG,'android.permission.POST_NOTIFICATIONS',check=False)
  else:reset_notification()
 print('Restored emulator power and permission settings; temporary account cleaned up.',flush=True)
