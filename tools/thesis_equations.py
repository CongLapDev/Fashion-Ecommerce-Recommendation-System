# -*- coding: utf-8 -*-
"""Explicit editable OMML: avoid ambiguous UnicodeMath automatic parsing."""
from xml.etree import ElementTree as E
M='http://schemas.openxmlformats.org/officeDocument/2006/math'
def node(tag):return E.Element('{'+M+'}'+tag)
def text(value):
    r=node('r');E.SubElement(r,'{'+M+'}t').text=value;return r
def add(parent,values):
    for v in values if isinstance(values,(list,tuple)) else [values]:parent.append(text(v) if isinstance(v,str) else v)
    return parent
def sub(base,index):
    n=node('sSub');add(E.SubElement(n,'{'+M+'}e'),base);add(E.SubElement(n,'{'+M+'}sub'),index);return n
def sup(base,power):
    n=node('sSup');add(E.SubElement(n,'{'+M+'}e'),base);add(E.SubElement(n,'{'+M+'}sup'),power);return n
def frac(top,bottom):
    n=node('f');add(E.SubElement(n,'{'+M+'}num'),top);add(E.SubElement(n,'{'+M+'}den'),bottom);return n
def total(lower,expression,upper=None,char='∑'):
    n=node('nary');pr=E.SubElement(n,'{'+M+'}naryPr');E.SubElement(pr,'{'+M+'}chr',{'{'+M+'}val':char})
    E.SubElement(pr,'{'+M+'}limLoc',{'{'+M+'}val':'subSup'})
    if upper is None:E.SubElement(pr,'{'+M+'}supHide',{'{'+M+'}val':'1'})
    add(E.SubElement(n,'{'+M+'}sub'),lower)
    add(E.SubElement(n,'{'+M+'}sup'),upper or '')
    add(E.SubElement(n,'{'+M+'}e'),expression);return n
def equations():
    s=sub;f=frac;P=s('P','eligible');ae=s('a','e');d=s('Δ','d');mu=s('μ','r');W=s('W','u,p');base=s('S','base');online=s('S','online');z=s('z','s,p')
    return [
      [ae,'(t)=',s('w','e'),' ',sup('e',['−0.01 ',d,'(e,t)'])],
      [s('A','u,c'),'(t)=',total('e∈Eᵤ(t); cat(e)=c',[s('a','e'),'(t)'])],
      [s('B','u,b'),'(t)=',total('e∈Eᵤ(t); brand(e)=b',[s('a','e'),'(t)'])],
      [s('Q','r'),'=(1−α)',s('x','j'),'+α',s('x','min(j+1,n−1)'),';  μ=',f(total('i=0',s('x','i'),'n−1'),'n')],
      ['N(x,m)=min(1,max(0,',f('x','m'),')) (m>0);  N(x,m)=0 (m≤0)'],
      [s('C','u,p'),'=N(',s('A','u,cₚ'),',',s('max','c'),s('A','u,c'),');  ',s('B','u,p'),'=N(',s('B','u,bₚ'),',',s('max','b'),s('B','u,b'),')'],
      [s('T','u,p'),'=',total('e∈Eᵤ(t); product(e)=p',[s('a','e'),'(t)']),';  ',s('I','u,p'),'=N(',s('T','u,p'),',',s('max','j∉Purchasedᵤ'),s('T','u,j'),')'],
      [s('P','p'),'=',f(['ln(1+max(0,',s('L','p'),'))'],['ln(1+',s('L','max'),')'])],
      [mu,'=',f(total('j',[s('n','j'),s('r','j')]),total('j',s('n','j'))),';  ',s('R','p'),'=',s('clip','[0,1]'),'(',f([s('n','p'),s('r','p'),'+5',s('μ','r')],['5(',s('n','p'),'+5)']),')'],
      [W,'=0.30',s('C','u,p'),'+0.20',s('B','u,p'),'+0.20',s('I','u,p'),'+0.15',s('P','p'),'+0.15',s('R','p')],
      [base,'(u,p)=',s('W','u,p'),s('M','price'),'(u,p) g'],
      [s('sim','price'),'(p,e)=max(0,1−',f(['|ln(',s('price','p'),')−ln(',s('price','e'),')|'],'ln 3'),')'],
      ['sim(p,e)=0.5',s('1','cₚ=cₑ'),'+0.3',s('1','bₚ=bₑ'),'+0.2',s('sim','price'),'(p,e)'],
      [z,'=',total('e∈Eₛ(t)',[s('v','e'),sup('2',f(['−',s('Δ','m'),'(e,t)'],'30')),' sim(p,e)'])],
      [s('M','session'),'(s,p)=1+0.5',f(s('z','s,p'),[s('z','s,p'),'+1']),';  ',online,'(u,s,p)=',s('S','base'),'(u,p)',s('M','session'),'(s,p)'],
      [s('S','select'),'(p;L)=',s('S','online'),'(p) ',sup('0.75',[s('D','c'),'(p,L)']),' ',sup('0.75',[s('D','b'),'(p,L)'])],
      ['A=Q−R;  Q≥0;  R≥0;  R≤Q'],
      [s('Precision','u'),'@K=',f(['|',s('R','u'),'@K∩',s('G','u'),'|'],'K'),';  ',s('Recall','u'),'@K=',f(['|',s('R','u'),'@K∩',s('G','u'),'|'],['|',s('G','u'),'|'])],
      ['HitRate@K=',f(total('u∈U',sub('1',['|',s('R','u'),'@K∩',s('G','u'),'|>0'])),'|U|')],
      [s('DCG','u'),'@K=',total('i=1',f(s('rel','u,i'),[s('log','2'),'(i+1)']),'K'),';  ',s('NDCG','u'),'@K=',f([s('DCG','u'),'@K'],[s('IDCG','u'),'@K'])],
      ['Coverage@K=',f(['|',total('u∈U',[s('R','u'),'@K'],char='⋃'),'|'],['|',P,'|'])],
      ['CTR=',f(s('N','clicked impressions'),s('N','valid impressions')),'×100%'],
    ]
