"""Builds docs/automation-report.html, one offline file, from docs/test-cases.md, docs/flows.md and the test sources.

Run from anywhere: python tools/report/build_report.py
Update by hand below: the run results, REGRESSION_RUNS / UNIT_TESTS, the feature-logic text and the blocked flows.
The open-items list is in template.html.
"""
import datetime,glob,json,os,re

REGRESSION_RUNS=148  # mvn test -Dsuite=regression -Dtestng.mode.dryrun=true
UNIT_TESTS=131       # mvn -q test -Dsuite=unit
DEVICE='Samsung Galaxy A20 (SM-A205F), Android 11'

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
runs=[("Full regression","2026-12-14 16:20","78 tests · 1 h 43 m",{"Passed":55,"Known bug":7,"Skipped":11,"Failed":5},"all 5 failures fixed and re-checked"),
      ("Smoke","2026-12-14 13:38","16 tests · 9 m 52 s",{"Passed":16},"commit 1f29aed"),
      ("P3 first phone run","2026-12-15 13:34","26 tests · 24 m",{"Passed":21,"Skipped":2,"Failed":3},"3 failures fixed; re-runs clean"),
      ("Unit suite","2026-12-15","131 tests · ~1 min",{"Passed":131},"no device")]
blocked=[("CART-04","Account without a saved address"),("CART-07","Order-confirmation state"),("HOME-05","Server banner fixture"),("SRCH-05","Visual search fixture"),("CART-02","Offers sheet"),("ORD-03","Exchange-eligible order"),("ENG-01/02","Rating sheet thresholds"),("COLL-03","test.occasion.slug"),("SELL-01..03","test.seller.id + bug #3")]

data=dict(rows=rows,flows=flows,bugs=bugs,tests=tests,screens=screens,loc=loc,logic=logic,runs=runs,blocked=blocked,
          regressionRuns=REGRESSION_RUNS,unitTests=UNIT_TESTS,device=DEVICE,date=datetime.date.today().isoformat())
tpl=open(R+'/tools/report/template.html',encoding='utf8').read()
# "</" would end the script block early if a doc ever contained it.
page=tpl.replace('/*DATA*/null',json.dumps(data,ensure_ascii=False).replace('</','<\\/'))
open(R+'/docs/automation-report.html','w',encoding='utf8',newline='\n').write(page)
print('docs/automation-report.html:',len(rows),'cases,',len(flows),'flows,',len(tests),'test methods,',len(bugs),'bugs')
