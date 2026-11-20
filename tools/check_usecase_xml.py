# -*- coding: utf-8 -*-
"""Check actual exported native geometry, markers, references and conditions."""
from pathlib import Path
from xml.etree import ElementTree as E
from collections import Counter
import hashlib,json
from database_routing import hits_box,segments,common_length
from usecase_readable_layout import shape_hit

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/use-cases-v2-20261109'
QA=ROOT/'backups/usecase-review-20261112'

def canonical(node):
    node=E.fromstring(E.tostring(node))
    for n in node.iter():n.text=None;n.tail=None
    return E.tostring(node)

def check():
    records=[];totals=Counter()
    pages=E.parse(OUT/'00-use-cases-v2.drawio').findall('diagram')
    for p in pages:
        standalone=E.parse(OUT/(p.get('id')+'.drawio')).find('diagram')
        assert canonical(p)==canonical(standalone),p.get('id')
        raw=p.findall('.//mxCell');cells={c.get('id'):c for c in raw};assert len(cells)==len(raw)
        rects={}
        def rect(k):
            if k in rects:return rects[k]
            c=cells[k];g=c.find('mxGeometry');x,y=float(g.get('x',0)),float(g.get('y',0));parent=c.get('parent')
            if parent not in (None,'0','1'):
                px,py,*_=rect(parent);x+=px;y+=py
            result=(x,y,float(g.get('width',0)),float(g.get('height',0)));rects[k]=result;return result
        bodies={k:dict(rect=rect(k),kind='ellipse' if c.get('useCaseSources') else 'actor' if 'shape=umlActor;' in c.get('style','') else 'text') for k,c in cells.items() if c.get('vertex')=='1' and (c.get('useCaseSources') or 'shape=umlActor;' in c.get('style','') or k.endswith('-label') and cells[c.get('parent')].get('edge')!='1')}
        paths=[];counts=Counter()
        for k,c in cells.items():
            for attr in ['source','target','parent']:
                if c.get(attr):assert c.get(attr) in cells,(p.get('id'),k,attr)
            if c.get('edge')!='1':continue
            kind=c.get('umlRelation');counts[kind]+=1
            style=dict(s.split('=',1) for s in c.get('style').split(';') if '=' in s)
            def endpoint(key,prefix):
                x,y,w,h=rect(key);xx,yy=float(style[prefix+'X']),float(style[prefix+'Y']);assert 0<=xx<=1 and 0<=yy<=1
                return (x+w*xx,y+h*yy)
            g=c.find('mxGeometry')
            points=[endpoint(c.get('source'),'exit')]+[(float(q.get('x')),float(q.get('y'))) for q in g.findall('Array/mxPoint')]+[endpoint(c.get('target'),'entry')]
            path=segments(points)
            if kind=='association':assert style['endArrow']=='none' and style.get('dashed')!='1'
            elif kind=='generalization':assert style['endArrow']=='block' and style['endFill']=='0'
            else:
                assert style['endArrow']=='open' and style['dashed']=='1'
                label=cells[k+'-uml-label'];assert label.get('parent')==k and '«'+kind+'»' in label.get('value')
                assert c.get('rationale')
                if kind=='extend':assert c.get('condition') and c.get('extensionPoint') in cells[c.get('target')].get('extensionPoints','')
            for key,shape in bodies.items():
                if key in (c.get('source'),c.get('target')):continue
                assert not any(shape_hit(a,b,shape,-1) for a,b in path),(p.get('id'),k,key,'intersects shape')
            for previous,other in paths:
                assert not any(common_length(a,b,cc,dd)>.05 for a,b in path for cc,dd in other),(p.get('id'),previous,k,'overlapping segment')
            paths.append((k,path))
        records.append(dict(page=p.get('id'),relationships=dict(counts),nativeGeometry='PASS',standaloneMatchesMaster=True));totals.update(counts)
    assert len(pages)==15
    evidence=json.loads((QA/'source-evidence.json').read_text(encoding='utf-8'))
    for key,expected in {**evidence['sourceSHA256'],**evidence['protectedSHA256']}.items():assert hashlib.sha256((ROOT/key).read_bytes()).hexdigest()==expected,key
    result=dict(pages=records,totalRelationships=dict(totals),sourceAndProtectedHashes='PASS',exportedGeometry='PASS',markersAndConditions='PASS')
    (QA/'exported-xml-validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    current=json.loads((OUT/'validation.json').read_text(encoding='utf-8'));current['independentExportedXmlCheck']='PASS'
    (OUT/'validation.json').write_text(json.dumps(current,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(dict(pages=len(pages),relationships=dict(totals),exportedGeometry='PASS',sourceAndProtectedHashes='PASS')))

if __name__=='__main__':check()
