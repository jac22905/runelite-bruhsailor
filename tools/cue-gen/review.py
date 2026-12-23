"""Lines whose prompts do not lead anywhere, or that lump several actions into one prompt."""
import json,re,sys
from collections import Counter,defaultdict
S=json.load(open('sentences.json')); D=json.load(open('cues_out.json'))['cues']; nz=lambda s:' '.join(s.split()).lower()
V=r"\b(?:talk|speak|buy|grab|kill|pickpocket|steal|start|complete|finish|use|go|run|head|teleport|make|smith|craft|fletch|cook|mine|chop|fish|bank|return|give|pick|collect|search|dig|climb|enter|catch|sell|get|take|do|build|plant|equip|cut|burn)\b"
by=defaultdict(list)
for c in D: by[c['step']].append(c)
def leads(c): return bool(c.get('targets') or c.get('area') or c.get('guide') or c.get('use') or c.get('items') or c.get('bank'))
rows=[]
for k in S:
    for x in S[k]:
        L=[c for c in by[k] if nz(c['match']) in nz(x['t'])]
        if not L: continue
        verbs=len(re.findall(V,re.sub(r'\([^)]*\)','',x['t']),re.I)); no=[c for c in L if not leads(c)]
        rows.append((k,x['i'],len(L),verbs,len(no),sum(not c.get('conditions') for c in L),x['t']))
if __name__=='__main__':
    ch=Counter(); 
    for r in rows:
        g=r[0].rsplit('.',1)[0]; ch[g,'lines']+=1; ch[g,'nowhere']+=r[4]==r[2]; ch[g,'lumped']+=(r[3]>=3 and r[2]==1)
    for g in sorted({a for a,_ in ch}): print(g,{b:ch[g,b] for b in('lines','nowhere','lumped')})
