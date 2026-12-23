"""Extracts Quest Helper's progress -> step tables into quest_guides.json."""
import re,json,os,glob,sys
from collections import Counter
from builddb import args,ids,NPC,ITEM,OBJ,BYID,W,QH
def consts(f):
    return {m.group(1):int(m.group(2),0) for m in re.finditer(r'public static final int (\w+) = (\w+);',open(W+f).read())}
VB,VP=consts('VarbitID.java'),consts('VarPlayerID.java')
ALL={'NpcID':{k:v[0] for k,v in NPC.items()},'ItemID':{k:v[0] for k,v in ITEM.items()},'ObjectID':{k:v[0] for k,v in OBJ.items()},'VarbitID':VB,'VarPlayerID':VP}
# sidebar lists may reuse a step's name; they must not replace the step
LISTY=re.compile(r'new (?:ArrayList|LinkedList|HashMap|PanelDetails|ArrayDeque)\b|(?:List|Arrays|Collections)\.')
def num(x,v=None):
    x=x.strip()
    if re.fullmatch(r'-?\d+',x): return int(x)
    m=re.fullmatch(r'(?:\w+\.)*(NpcID|ItemID|ObjectID|VarbitID|VarPlayerID)\.(\w+)',x)
    if m: return ALL[m.group(1)].get(m.group(2))
    if v and x in v.ints: return v.ints[x]
    return None
def enumvars(f,cls):
    t=open(QH+'questinfo/'+f).read()
    return {m.group(1):num(m.group(2)) for m in re.finditer(r'^\s*(\w+)\(([\w.]+)\)',t,re.M)}
QVB,QVP=enumvars('QuestVarbits.java',0),enumvars('QuestVarPlayer.java',0)
# ItemCollections: NAME(..., ItemID.A, ItemID.B ...)
COL={}
ct=open(QH+'collections/ItemCollections.java').read()
for m in re.finditer(r'^\t(\w+)\(',ct,re.M):
    a,_=args(ct,m.end()); COL[m.group(1)]=[z for z in (num(k) for k in re.findall(r'ItemID\.\w+',' '.join(a))) if z]
RFD={'RECIPE_FOR_DISASTER_DWARF':'MOUNTAIN_DWARF','RECIPE_FOR_DISASTER_WARTFACE_AND_BENTNOZE':'WARTFACE__BENTNOZE','RECIPE_FOR_DISASTER_PIRATE_PETE':'PIRATE_PETE','RECIPE_FOR_DISASTER_LUMBRIDGE_GUIDE':'LUMBRIDGE_GUIDE','RECIPE_FOR_DISASTER_EVIL_DAVE':'EVIL_DAVE','RECIPE_FOR_DISASTER_MONKEY_AMBASSADOR':'KING_AWOWOGEI','RECIPE_FOR_DISASTER_SIR_AMIK_VARZE':'SIR_AMIK_VARZE','RECIPE_FOR_DISASTER_SKRACH_UGLOGWEE':'SKRACH_UGLOGWEE'}
quests={}
for m in re.finditer(r'^\t(\w+)\(\s*new (\w+)\(\),(.*)$',open(QH+'questinfo/QuestHelperQuest.java').read(),re.M):
    q,c,rest=m.groups(); r=re.search(r'Quest\.(\w+)',rest); vb=re.search(r'QuestVarbits\.(\w+)',rest); vp=re.search(r'QuestVarPlayer\.(\w+)',rest)
    name='RECIPE_FOR_DISASTER__'+RFD[q] if q in RFD else 'RECIPE_FOR_DISASTER__ANOTHER_COOKS_QUEST' if q=='RECIPE_FOR_DISASTER_START' else (r.group(1) if r and 'getId' not in rest else q)
    v=('varbit',QVB.get(vb.group(1))) if vb else ('varp',QVP.get(vp.group(1))) if vp else None
    if q=='SHIELD_OF_ARRAV_PHOENIX_GANG': name='SHIELD_OF_ARRAV'
    if v and v[1] is not None: quests[name]=(c,v)
STEP=r'\w*(?:Step|Stepper|Puzzle\w*|Solver)'
def rest_calls(t,i):
    """method calls chained after position i: [(name,args)]"""
    out=[]
    while True:
        m=re.match(r'\s*\.\s*(\w+)\(',t[i:])
        if not m: return out,i
        a,j=args(t,i+m.end()); out.append((m.group(1),a)); i=j+1
class V: pass
unk=Counter()
def strs(x): return ''.join(re.findall(r'"((?:[^"\\]|\\.)*)"',x)).replace('\\"','"').replace("\\'","'").replace('\\n',' ')
def load(path):
    t=re.sub(r'/\*.*?\*/','',open(path,encoding='utf-8').read(),flags=re.S); t=re.sub(r'(?m)(^|\s)//.*$','',t)
    v=V(); v.t=t; v.expr={}; v.calls={}; v.ints={}; v.puts={}
    for m in re.finditer(r'\bint (\w+)\s*=\s*(\d+)\s*;',t): v.ints[m.group(1)]=int(m.group(2))
    # assignments  name = <expr>;
    for m in re.finditer(r'(?<![=!<>\w.])(\w+)\s*=\s*(?!=)',t):
        i=m.end(); d=0;q=False;j=i
        while j<len(t):
            c=t[j]
            if q:
                if c=='\\': j+=1
                elif c=='"': q=False
            elif c=='"': q=True
            elif c in '([{': d+=1
            elif c in ')]}': d-=1
            elif c==';' and d==0: break
            if d<0: break
            j+=1
        e=t[i:j].strip()
        if d==0 and (m.group(1) not in v.expr or 'new ' in e) and not (m.group(1) in v.expr and LISTY.match(e)): v.expr[m.group(1)]=e
    for m in re.finditer(r'(?m)(?:^|[;{}])\s*(\w+)\s*\.\s*(\w+)\(',t):
        a,j=args(t,m.end()); L=v.calls.setdefault(m.group(1),[]); L.append((m.group(2),a)); L.extend(rest_calls(t,j+1)[0])
    for m in re.finditer(r'(?:\bsteps|(?<=[\s>)]))\.put\(',t):
        a,_=args(t,m.end()); n=num(a[0],v)
        if n is not None and len(a)>1: v.puts[n]=a[1]
    return v
def split(e):
    """'new X(a,b).c(d)' -> (head, args, chain)"""
    m=re.match(r'(?:new\s+)?([\w.]+)\s*(?:<[^>]*>)?\(',e)
    if not m: return None
    a,j=args(e,m.end()); ch,_=rest_calls(e,j+1); return m.group(1),a,ch
def wp(x,v):
    m=re.match(r'^new WorldPoint\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)$',x.strip())
    if m: return [int(k) for k in m.groups()]
    if x.strip() in v.expr and v.expr[x.strip()]!=x.strip(): return wp(v.expr[x.strip()],v) if 'WorldPoint' in v.expr[x.strip()] else None
def zone(x,v,d=0):
    x=x.strip()
    if x in v.expr and d<3: return zone(v.expr[x],v,d+1)
    s=split(x)
    if not s or s[0]!='Zone': return None
    p=[wp(a,v) for a in s[1]]
    if len(p)==2 and all(p): return [min(p[0][0],p[1][0]),min(p[0][1],p[1][1]),max(p[0][0],p[1][0]),max(p[0][1],p[1][1]),min(p[0][2],p[1][2]),max(p[0][2],p[1][2])]
    if len(p)==1 and p[0]: return [p[0][0],p[0][1],p[0][0],p[0][1],p[0][2],p[0][2]]
    n=[num(a,v) for a in s[1]]
    if n and n[0] is not None:
        bx,by=(n[0]>>8)<<6,(n[0]&255)<<6; pl=[n[1],n[1]] if len(n)>1 and n[1] is not None else [0,3]
        return [bx,by,bx+63,by+63]+pl
OP={'GREATER_EQUAL':'>=','GREATER':'>','LESS':'<','LESS_EQUAL':'<=','EQUAL':'=','NOT_EQUAL':'!='}
def item(x,v,d=0):
    """-> {'ids':[..],'n':qty,'name':..} or None"""
    x=x.strip()
    if d>5: return None
    m=re.fullmatch(r'(\w+)((?:\.\w+\(.*\))*)',x,re.S)
    if m and m.group(1) in v.expr:
        b=item(v.expr[m.group(1)],v,d+1)
        if not b: return None
        b=dict(b,ids=list(b['ids'])); ch=(v.calls.get(m.group(1),[]) if d==0 or not m.group(2) else [])+rest_calls(m.group(2),0)[0]
    else:
        s=split(x)
        if not s or s[0] not in('ItemRequirement','KeyringRequirement'): return None
        a=[z for z in s[1] if z not in('true','false')]
        nm=strs(a[0]) if a and a[0].startswith('"') else None
        if nm is None or len(a)<2: return None
        c=re.match(r'ItemCollections\.(\w+)',a[1]); I=COL.get(c.group(1)) if c else [z for z in (num(k,v) for k in (re.findall(r'ItemID\.\w+',a[1]) or [a[1]])) if z]
        if not I or I==[-1]: return None
        b={'ids':I,'n':(num(a[2],v) or 1) if len(a)>2 else 1,'name':nm}; ch=s[2]
    for n,a in ch:
        if n=='addAlternates': b['ids']+= [z for k in a for z in ([num(k,v)] if num(k,v) else COL.get(k.split('.')[-1],[])) if z and z not in b['ids']]
        if n=='quantity' and a and num(a[0],v) is not None: b['n']=num(a[0],v)
    return b
def cond(x,v,d=0):
    x=x.strip()
    if d>9: return None
    s=split(x)
    if not s:
        if x in v.expr: return cond(v.expr[x],v,d+1)
        return None
    h,a,ch=s
    if h in('and','or','not','nor','nand','Conditions'):
        op=h
        if h=='Conditions':
            op='and'
            if a and a[0] in('true','false'): a=a[1:]
            if a and a[0].startswith('LogicType'): op=a[0].split('.')[-1].lower(); a=a[1:]
            if a and re.match(r'Operation|\d',a[0]): return None
        k=[cond(z,v,d+1) for z in a]
        if op in('or','nand'):
            if op=='or': k=[z for z in k if z]        # an unknown alternative just can't match
            elif None in k: return None
        elif None in k: return None
        if not k: return None
        return [op]+k if op!='not' or len(k)==1 else ['nor']+k
    if h=='ZoneRequirement.square':
        p=[num(z,v) for z in a]
        if None in p or len(p)!=6: return None
        return ['zone',[[min(p[0],p[3]),min(p[1],p[4]),max(p[0],p[3]),max(p[1],p[4]),min(p[2],p[5]),max(p[2],p[5])]]]
    if h=='ItemRequirements':
        op='or' if 'LogicType.OR' in a else 'and'; k=[cond(z,v,d+1) for z in a if not z.startswith(('"','LogicType'))]
        if op=='or': k=[z for z in k if z]
        return [op]+k if k and None not in k else None
    if h=='ZoneRequirement':
        z=[zone(k,v) for k in a if not k.startswith('"') and k not in('true','false')]
        if not z or None in z: return None
        r=['zone',z]; return ['not',r] if 'false' in a else r
    if h=='VarbitRequirement' or h=='VarplayerRequirement':
        kind='vb' if h[3]=='b' else 'vp'; a=[z for z in a if not z.startswith('"')]
        i=num(a[0],v)
        if i is None: return None
        if len(a)>=3 and a[1] in('true','false') and num(a[2],v) is not None: return ['bit',kind,i,num(a[2],v),a[1]=='true']
        o='=';val=None
        for z in a[1:]:
            z2=z.split('.')[-1]
            if z2 in OP: o=OP[z2]
            elif val is None: val=num(z,v)
        return [kind,i,o,val] if val is not None else None
    if h in('NpcCondition','NpcRequirement','ObjectCondition'):
        I=[num(z,v) for z in a if num(z,v)]
        return [('npc' if h[0]=='N' else 'obj'),I] if I else None
    if h in('ItemRequirement','KeyringRequirement') or x.split('.')[0] in v.expr:
        r=item(x,v)
        if r: return ['item',r['ids'],r['n']]
    if h=='ItemOnTileRequirement': return None
    unk[h]+=1; return None
def leaf(name,e,v):
    s=split(e)
    if not s: return None
    h,a,ch=s; ch=ch+v.calls.get(name,[]) if name else ch
    st={}; txt=next((strs(z) for z in a if z.lstrip().startswith('"')),'')
    kind=None
    h=h.split('.')[0]
    if h.startswith('Npc') or h=='NpcEmoteStep': kind='npc'
    elif h in('ObjectStep','ObjectEmoteStep'): kind='obj'
    elif h=='ItemStep': kind='item'
    I=[]
    if kind in('npc','obj') and len(a)>1:
        I=[z for z in (num(k,v) for k in (re.findall(r'(?:NpcID|ObjectID)\.\w+',a[1]) or [a[1]])) if z]
        for n,b in ch:
            if n in('addAlternateNpcs','addAlternateObjects'): I+=[z for z in (num(k,v) for b1 in b for k in (re.findall(r'(?:NpcID|ObjectID)\.\w+',b1) or [b1])) if z]
    pt=next((w for w in (wp(z,v) for z in a) if w),None)
    its=[]
    for z in a[1:]:
        if z.startswith('"') or 'WorldPoint' in z: continue
        r=item(z,v)
        if r and not any(y['ids']==r['ids'] for y in its): its.append(r)
    if kind=='item' and its: I=its[0]['ids']
    if txt: st['text']=txt
    if kind and I: st[kind]=list(dict.fromkeys(I))[:12]
    if pt: st['pt']=pt
    if its: st['items']=[{'id':r['ids'][0],'name':r['name'],**({'qty':r['n']} if r['n']>1 else {}),**({'alt':r['ids'][1:]} if len(r['ids'])>1 else {})} for r in its[:12]]
    dl=[]
    for n,b in ch:
        if n in('addDialogStep','addDialogSteps'): dl+=[strs(z) for z in b if z.startswith('"')]
        if n in('addDialogStepWithExclusion','addDialogStepWithExclusions') and b: dl+=[strs(b[0])]
    dl=[z for z in dict.fromkeys(dl) if z.strip()]
    if dl: st['dlg']=dl
    return st if (st.get('text') or st.get('pt')) else None
def build(x,v,d=0,seen=()):
    """step expression -> [ [cond|None, leaf], ... ] in Quest Helper's evaluation order"""
    x=x.strip(); name=None
    if d>12 or x in seen: return []
    if re.fullmatch(r'\w+',x):
        name=x
        if x not in v.expr: return []
        e=v.expr[x]
        if re.fullmatch(r'\w+',e): return build(e,v,d+1,seen+(x,))
    else: e=x
    s=split(e)
    if not s: return []
    h,a,ch=s; ch=ch+(v.calls.get(name,[]) if name else [])
    mm=re.fullmatch(r'(\w+)\.(copy|puzzleWrapStep\w*)',h)
    if mm:
        own=[]
        for n,b in ch:
            if n=='addStep' and len(b)>1:
                c=cond(b[0],v)
                if c: own+=[[c if c2 is None else ['and',c,c2],l] for c2,l in build(b[1],v,d+1,seen+(x,))]
        return own+build(mm.group(1),v,d+1,seen+(x,))
    if not e.startswith('new') and not re.match(r'\w+Step\.with',e):                        # helper method returning a step
        m=re.search(r'\b'+re.escape(h)+r'\([^)]*\)\s*\{(.*?)\n\t\}',v.t,re.S)
        r=m and re.search(r'return (\w+);',m.group(1))
        return build(r.group(1),v,d+1,seen+(x,)) if r else []
    if h in('ConditionalStep','ReorderableConditionalStep','PuzzleWrapperStep') and len(a)>1:
        base=next((z for z in a[1:] if not z.startswith('"')),None)
        if h=='PuzzleWrapperStep': return build(base,v,d+1,seen+(x,)) if base else []
        out=[]
        for n,b in ch:
            if n!='addStep' or not b: continue
            if len(b)==1: continue
            c=cond(b[0],v)
            if c is None: stat['branch_skipped']+=1; continue
            stat['branch']+=1
            for c2,l in build(b[1],v,d+1,seen+(x,)): out.append([c if c2 is None else ['and',c,c2],l])
        return out+(build(base,v,d+1,seen+(x,)) if base else [])
    l=leaf(name,e,v)
    return [[None,l]] if l else []
stat=Counter(); out={}
if __name__=='__main__':
    files={os.path.basename(f)[:-5]:f for f in glob.glob(QH+'helpers/**/*.java',recursive=True)}
    empty=[]
    for q,(c,(k,i)) in sorted(quests.items()):
        if c not in files or not re.search(r'/(quests|miniquests|mqhelpers)/',files[c]): continue
        v=load(files[c]); st={}
        for n,x in sorted(v.puts.items()):
            b=build(x,v)
            # nothing after an unconditional branch can be reached
            cut=next((j for j,z in enumerate(b) if z[0] is None),None)
            if cut is not None: b=b[:cut+1]
            st[n]=b                                   # an empty stage is kept: it means "no usable step"
            if not b: stat['stage_empty']+=1
            stat['stage']+=1
        if any(st.values()): out[q]={'var':k,'id':i,'stages':[{'at':n,'steps':[dict(l,**({'if':c} if c else {})) for c,l in b]} for n,b in sorted(st.items())]}
        else: empty.append(q)
    json.dump(out,open(W+'quest_guides.json','w'),ensure_ascii=False,separators=(',',':'))
    print(len(out),'quests',dict(stat),os.path.getsize(W+'quest_guides.json')//1024,'KB'); print('no table:',empty); print('unknown conditions',unk.most_common(14))
    for q in('THE_RESTLESS_GHOST','X_MARKS_THE_SPOT'):
        for s in out[q]['stages']: print(q,s['at'],[(json.dumps(z.get('if'))[:90],z.get('text','')[:70],z.get('pt')) for z in s['steps']])
