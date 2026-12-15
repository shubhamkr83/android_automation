"""Builds docs/automation-report.html, one offline file, from docs/test-cases.md, docs/flows.md and the test sources.

Run from anywhere: python tools/report/build_report.py
Run history, results, retries and durations come from logs/ (git-ignored, so build on the test PC and copy
the HTML to the mirror repo). Update by hand below: REGRESSION_RUNS / UNIT_TESTS, the feature-logic text and the blocked flows.
The open-items list is in template.html.
"""
import datetime,glob,json,os,re

REGRESSION_RUNS=148  # mvn test -Dsuite=regression -Dtestng.mode.dryrun=true
UNIT_TESTS=131       # mvn -q test -Dsuite=unit
DEVICE='Samsung Galaxy A20 (SM-A205F), Android 11'
# Failures fixed and re-run on the phone in runs whose logs were not kept (worktree runs). Shown beside the stale result.
RECHECKED={
    'MilestoneTest.milestoneCouponsApplyAndRemoveWithCartValue':'2026-12-15',
    'MilestoneTest.viewParcelAmountMatchesCartOnAllPages':'2026-12-15',
    'MilestoneTest.milestoneDetailsShownBesideViewParcel':'2026-12-15',
    'SearchTest.bucketChipFiltersResults':'2026-12-15',
    'SettingsTest.staticPagesOpen':'2026-12-15',
}

R=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))).replace('\\','/')
tc=open(R+'/docs/test-cases.md',encoding='utf8').read()
rows=[];sec=None
for line in tc.splitlines():
    if line.startswith('## '): sec=line[3:].strip()
    c=[x.strip() for x in line.strip().strip('|').split('|')]
    if line.startswith('|') and len(c)>=7 and c[0] not in('Flow','---') and not c[0].startswith('-'):
        st=c[3]; s='covered' if st.startswith('✅') else 'na' if st.startswith('➖') else 'open'
        m=re.findall(r'`([A-Za-z]+\.[A-Za-z]+)`',st)
        rows.append(dict(area=sec,flow=c[0],type=c[1].lower(),case=c[2],status=s,tests=m,note=re.sub(r'`[^`]*`','',st).strip('✅⬜➖ ()'),auto=c[4],pri=c[5],ref=c[6]))
fl=open(R+'/docs/flows.md',encoding='utf8').read()
i=fl.index('## 1. Coverage'); j=fl.index('\n## 2',i)
flows=[]
for line in fl[i:j].splitlines():
    c=[x.strip() for x in line.strip().strip('|').split('|')]
    if line.startswith('|') and len(c)>=5 and re.match(r'[A-Z]+-\d',c[0]):
        flows.append(dict(id=c[0],name=c[1],pri=c[2],suite=c[3],status=re.sub(r'\s*\(.*','',c[4]).strip(),raw=c[4]))
# A numbered bug runs over indented continuation lines; a bold lead sentence is its title.
bugs=[]
for line in fl[fl.index('### App bugs and risks'):].splitlines()[1:]:
    m=re.match(r'(\d+)\.\s+(.+)',line)
    if m: bugs.append(dict(n=int(m.group(1)),text=m.group(2)))
    elif bugs and line.startswith('   ') and line.strip(): bugs[-1]['text']+=' '+line.strip()
    elif bugs and line.strip(): break
for b in bugs: b['text']=b['text'].replace('**','')
tests=[]
for f in glob.glob(R+'/src/test/java/com/navo/qa/tests/**/*Test.java',recursive=True):
    if f.endswith('BaseTest.java'): continue
    s=open(f,encoding='utf8').read(); cls=os.path.basename(f)[:-5]; area=f.replace('\\','/').split('/tests/')[1].split('/')[0]
    for m in re.finditer(r'@Test\((.*?)\)\s*public void (\w+)',s,re.S):
        a=m.group(1); g=re.findall(r'"(smoke|regression|quarantine)"',a); d=re.search(r'description\s*=\s*"([^"]*)"',a)
        tests.append(dict(cls=cls,area=area,name=m.group(2),groups=g,desc=d.group(1) if d else '',dp='dataProvider' in a))
screens=len(glob.glob(R+'/src/main/java/com/navo/qa/screens/*.java'))

# ---- Run history from logs/TestLogs_*.log (git-ignored: only the PC that ran the tests has them) ----
LINE=re.compile(r'^(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d) \[\w+ *\] \[[^\]]*\] TestListener - (.*)$')
def secs(t): return datetime.datetime.strptime(t,'%Y-%m-%d %H:%M:%S')
runs_log=[]; cur_run=None; started=None
for f in sorted(glob.glob(R+'/logs/TestLogs_*.log')):
    for line in open(f,encoding='utf8',errors='replace'):
        m=LINE.match(line.rstrip('\n'))
        if not m: continue
        t,msg=m.groups()
        if msg.startswith('Suite started: '):
            cur_run=dict(suite=msg[15:].strip(),start=t,end=None,attempts=[]); runs_log.append(cur_run); continue
        if cur_run is None: continue
        if msg.startswith('Suite finished'): cur_run['end']=t; continue
        if msg.startswith('START '):
            started=dict(test=msg[6:].strip(),start=t); continue
        mm=re.match(r'(PASS|FAIL|SKIP|KNOWN_BUG|RETRY) (\w+)(?::\s*(.*))?$',msg)
        if mm and started and started['test'].endswith('.'+mm.group(2)):
            cur_run['attempts'].append(dict(test=started['test'],outcome=mm.group(1),why=(mm.group(3) or '')[:220],
                start=started['start'],secs=(secs(t)-secs(started['start'])).total_seconds()))
            started=None
history=[]
for r in runs_log:
    a=r['attempts']
    if not a: continue
    # A dry run (-Dtestng.mode.dryrun) logs every test as passed in about no time.
    r['dry']=sum(x['secs'] for x in a)/len(a)<2
    # One result per case: a retried attempt is replaced by the next attempt of the same test; a data-provider
    # test logs one START per case, so its cases stay separate.
    res=[]
    for x in a:
        if res and res[-1]['outcome']=='RETRY' and res[-1]['test']==x['test']:
            res[-1]=dict(x,retried=True)
        else:
            res.append(dict(x,retried=False))
    r['results']=res
    if not r['dry']: history.append(r)
runs_out=[]
for r in history:
    c={'Passed':0,'Known bug':0,'Skipped':0,'Failed':0}
    for x in r['results']: c[{'PASS':'Passed','KNOWN_BUG':'Known bug','SKIP':'Skipped','FAIL':'Failed','RETRY':'Failed'}[x['outcome']]]+=1
    dur=(secs(r['end'] or r['attempts'][-1]['start'])-secs(r['start'])).total_seconds()
    runs_out.append(dict(suite=r['suite'],start=r['start'],minutes=round(dur/60),counts=c,retried=sum(x['retried'] for x in r['results'])))
latest={}; retries={}; durs={}
RANK={'FAIL':4,'RETRY':4,'KNOWN_BUG':3,'SKIP':2,'PASS':1}
for r in history:
    per={}
    for x in r['results']:
        per.setdefault(x['test'],[]).append(x)
        if x['outcome'] in ('PASS','KNOWN_BUG','SKIP'): durs.setdefault(x['test'],[]).append(x['secs'])
        st=retries.setdefault(x['test'],dict(cases=0,retried=0,passedOnRetry=0))
        st['cases']+=1
        if x['retried']:
            st['retried']+=1
            if x['outcome']=='PASS': st['passedOnRetry']+=1
    for t,xs in per.items():
        # A data-provider test's result is its worst case in that run.
        w=max(xs,key=lambda x:RANK[x['outcome']])
        latest[t]=dict(outcome='FAIL' if w['outcome']=='RETRY' else w['outcome'],date=xs[0]['start'],why=w['why'],
                       cases=len(xs),suite=r['suite'],retried=any(x['retried'] for x in xs))
# Skip reasons written in the test source (first SkipException of each @Test method, helpers not followed).
skipsrc={}
for f in glob.glob(R+'/src/test/java/com/navo/qa/tests/**/*Test.java',recursive=True):
    src=open(f,encoding='utf8').read(); cls=os.path.basename(f)[:-5]
    ms=list(re.finditer(r'public void (\w+)\(',src))
    for i,m in enumerate(ms):
        bd=src[m.end():(ms[i+1].start() if i+1<len(ms) else len(src))]
        sk=re.search(r'SkipException\(\s*"([^"]*)',bd)
        if sk: skipsrc[cls+'.'+m.group(1)]=sk.group(1)
# Known-bug checks: the @Test methods that reach KnownBug.check(N, ...), directly or through helpers in the class.
bugtests={}
DECL=re.compile(r'^\s*(?:public|private|protected)[^=;(\n]*?\b(\w+)\s*\(',re.M)
for f in glob.glob(R+'/src/test/java/com/navo/qa/tests/**/*Test.java',recursive=True):
    src=open(f,encoding='utf8').read(); cls=os.path.basename(f)[:-5]
    decls=[(m.start(),m.group(1)) for m in DECL.finditer(src)]
    body={n:src[pos:(decls[i+1][0] if i+1<len(decls) else len(src))] for i,(pos,n) in enumerate(decls)}
    testnames={m.group(1) for m in re.finditer(r'@Test\((?:.*?)\)\s*public void (\w+)',src,re.S)}
    def reaching(name,depth=0):
        if name in testnames: return {name}
        if depth>3: return set()
        out=set()
        for n,bd in body.items():
            if n!=name and re.search(r'\b'+name+r'\s*\(',bd): out|=reaching(n,depth+1)
        return out
    for n,bd in body.items():
        for m in re.finditer(r'KnownBug\.check\((\d+)',bd):
            for t in reaching(n): bugtests.setdefault(int(m.group(1)),[]).append(cls+'.'+t)
for t in tests:
    k=t['cls']+'.'+t['name']; L=latest.get(k); t['last']=L; t['secs']=round(sum(durs[k])/len(durs[k])) if k in durs else None
    t['rechecked']=RECHECKED.get(k)
    if L: L['why']=re.sub(r'^[\w.]+(Exception|Error): ','',L['why'])
    t['canSkip']=skipsrc.get(k)
    t['retry']=retries.get(k); t['bugs']=sorted(n for n,ts in bugtests.items() if k in ts)
for b in bugs: b['tests']=sorted(set(bugtests.get(b['n'],[])))
loc=sum(len(open(f,encoding='utf8').read().splitlines()) for f in glob.glob(R+'/src/**/*.java',recursive=True))
for r in rows: r['pri']=r['pri'].replace('*','') or '—'
logic=[
 ("Login & language","AUTH-01..03","Debug build skips OTP: a 10-digit number goes straight to Home. The number field inserts a space after the 5th digit; Send stays disabled below 10 digits. With no language chosen the app runs in Hindi; the last tapped language wins. Logout asks Yes/No; No keeps the session."),
 ("Navigation","NAV-01","Four bottom tabs (Home, Collections, TV, Orders); Collections and TV only in the india zone. TV hides the bar. Back from any tab returns Home. Re-tapping Orders/Collections pushes a second copy (bug #17)."),
 ("Home feed","HOME-01..07","Category toggles Saree / Kurti-Set / Men; the choice is saved and preselected on Collections and TV. Tapping the selected toggle does nothing. The feed keeps its scroll after a product + Back. No offline/error UI: the shimmer just stays (bug #6)."),
 ("Search","SRCH-01..05","Fetches only when the trimmed query is longer than 2 characters. Recent searches: saved after a 1 s debounce, at most 10, newest first, case-insensitive, blank never saved. Bucket chips are single-select and reload page 1 for the bucket."),
 ("Listing: sort & filter","LIST-01..03","Sort and filter work on a 35-card page. Clear All clears filters but keeps the sort. Price sort and price filter use the MRP, not the shown price (bugs #13, #14)."),
 ("Cart rules","CART-01..14","Free delivery from ₹7,000 (hint 'Free above ₹7,000 (Unlock by adding ₹X more)'). Milestone coupons: ₹250 @ ₹15k, ₹400 @ ₹25k, ₹600 @ ₹50k, ₹1,200 @ ₹1L, ₹3,200 @ ₹2L, ₹8,000 @ ₹5L. Line = price × pieces × sets; quantity 1–10 sets (2–5 when nearly sold out). Booking amount = max(₹999, 5% of cart). 'Go back?' sheet on the 2nd Back, then every 6th, up to 60. Totals use the MRP total; price checks use the shown price."),
 ("Orders & wallet","ORD-01..04","Orders page in 5s with infinite scroll and no repeats; detail status matches the row. Invoice opens in a Chrome tab. Wallet shows 4 more transactions per 'Show More'."),
 ("Profile & settings","PROF/SET","Pincode below 6 digits clears City and State. Sell on Navo rejects blank name/shop/city with one toast. Settings link and Wallet Back return to Settings."),
 ("Chat (Neha)","CHAT-01..05","Each entry source opens its own opener and chips. Blank input sends nothing. Offer synonyms (offer / COUPON / chhoot) get the offers reply. Expert online Mon–Sat 10:00–18:59; video call only then."),
 ("Refer & deep links","REF / ENG-03","Refer number: 10 digits, no leading 0, 11th digit refused. bizup.app and navofashion.in links route in-app; unknown paths open the website in a Chrome tab; /order-details without id crashes (bug #15); /cart during app start can hang (bug #16)."),
]
blocked=[("CART-04","Account without a saved address"),("CART-07","Order-confirmation state"),("HOME-05","Server banner fixture"),("SRCH-05","Visual search fixture"),("CART-02","Offers sheet"),("ORD-03","Exchange-eligible order"),("ENG-01/02","Rating sheet thresholds"),("COLL-03","test.occasion.slug"),("SELL-01..03","test.seller.id + bug #3")]

data=dict(runsLog=runs_out,rows=rows,flows=flows,bugs=bugs,tests=tests,screens=screens,loc=loc,logic=logic,blocked=blocked,
          regressionRuns=REGRESSION_RUNS,unitTests=UNIT_TESTS,device=DEVICE,date=datetime.date.today().isoformat())
tpl=open(R+'/tools/report/template.html',encoding='utf8').read()
# "</" would end the script block early if a doc ever contained it.
page=tpl.replace('/*DATA*/null',json.dumps(data,ensure_ascii=False).replace('</','<\\/'))
open(R+'/docs/automation-report.html','w',encoding='utf8',newline='\n').write(page)
print('docs/automation-report.html:',len(rows),'cases,',len(flows),'flows,',len(tests),'test methods,',len(bugs),'bugs')
