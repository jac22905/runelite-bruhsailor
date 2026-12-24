"""Every achievement diary task from Quest Helper: the flag the game sets, and where to go."""
import re,os,glob,json,sys
Q=os.environ.get('QUEST_HELPER','/home/claude/zoinkwiz/quest-helper'); W=os.environ.get('CUEGEN_WORK','.')+'/'
def ids(*fs): return {n:int(v,0) for f in fs for n,v in re.findall(r'static final int (\w+) = (\w+);',open(W+f).read()) if re.match(r'(0x)?[\da-fA-F_]+$',v)}
VP,VB,OB,NP=ids('VarPlayerID.java'),ids('VarbitID.java'),ids('ObjectID1.java','ObjectID.java'),ids('NpcID.java')
out=[]
for f in sorted(glob.glob(Q+'/src/main/java/com/questhelper/helpers/achievementdiaries/*/*.java')):
    s=re.sub(r'\s+',' ',open(f).read()); name=os.path.basename(f)[:-5]
    req={}
    for v,a,b in re.findall(r'(\w+) = new VarplayerRequirement\(VarPlayerID\.(\w+), false, (\d+)\)',s): req[v]={'type':'VARP_BIT','varp':VP[a],'bit':int(b)}
    for v,a,b in re.findall(r'(\w+) = new VarbitRequirement\(VarbitID\.(\w+), (?:Operation\.\w+, )?(\d+)\)',s):
        if v.startswith('not') and a in VB: req[v]={'type':'VARBIT','varbit':VB[a],'level':int(b)+1}
    task=dict(re.findall(r'(\w+) = new ConditionalStep\(this, (\w+)\)',s))
    steps={v:(k,b) for v,k,b in re.findall(r'(\w+) = new (\w*Step)\(this, (.*?"(?:[^"\\]|\\.)*")',s)}
    for v,t in re.findall(r'addStep\((not\w+), (\w+)\)',s):
        if v not in req: continue
        st=task.get(t,t); L=[]
        # the first step may only be the way in; list every step this task uses
        for u in dict.fromkeys(re.findall(r'\b'+t+r'\.addStep\([^;]*?, (\w+)\)',s)+[st]):
            if u in steps:
                k,b=steps[u]; p=re.search(r'new WorldPoint\((\d+), (\d+), (\d+)\)',b); i=re.search(r'(ObjectID|NpcID)\.(\w+)',b); x=re.search(r'"((?:[^"\\]|\\.)*)"$',b)
                L.append({'step':u,'kind':k[:6],'id':i and (OB if i[1]=='ObjectID' else NP).get(i[2]),'pt':p and [int(z) for z in p.groups()],'text':x and x[1]})
        out.append({'diary':name,'task':v[3:],'flag':req[v],'steps':L})
json.dump(out,open(W+'diaries.json','w'),indent=1)
if __name__=='__main__':
    for d in out:
        if len(sys.argv)<2 or re.search(sys.argv[1],d['diary']): print(d['diary'],d['task'],[v for k,v in d['flag'].items() if k!='type'],' || '.join(f"{x['id']} {x['pt']} {x['text']}" for x in d['steps'])[:260])
