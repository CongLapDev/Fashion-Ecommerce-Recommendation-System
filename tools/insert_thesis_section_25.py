"""Replace section 2.5 only, preserving the DOCX package and native Word equations."""
from pathlib import Path
from xml.dom import minidom as D
from xml.etree import ElementTree as E
from zipfile import ZipFile, ZIP_DEFLATED
import copy
import hashlib
import json
import re
import shutil

ROOT=Path(__file__).resolve().parents[1]
SOURCE=Path('D:/down chrome/Muc_2_5_bien_tap_van_phong_APA.md')
TARGET=ROOT/'deliverables/Bao_cao_do_an_HCL_Fashion_Hoan_chinh_20261110.docx'
QA=ROOT/'backups/thesis-section-25-20261116'
W='http://schemas.openxmlformats.org/wordprocessingml/2006/main'
M='http://schemas.openxmlformats.org/officeDocument/2006/math'
E.register_namespace('w',W);E.register_namespace('m',M)


def el(tag,**attrs):
    ns=M if tag.startswith('m:') else W
    return E.Element('{'+ns+'}'+tag.split(':')[1],{'{'+ns+'}'+k:str(v) for k,v in attrs.items()})


def mt(s,normal=False):
    r=el('m:r')
    if normal:
        pr=el('m:rPr');pr.append(el('m:sty',val='p'));r.append(pr)
    rp=el('w:rPr');rp.append(el('w:rFonts',ascii='Cambria Math',hAnsi='Cambria Math'));r.append(rp)
    t=el('m:t');t.set('{http://www.w3.org/XML/1998/namespace}space','preserve');t.text=s;r.append(t)
    return r


class Math:
    symbols={'lambda':'λ','Delta':'Δ','mu':'μ','alpha':'α','in':'∈','notin':'∉','leq':'≤','geq':'≥','approx':'≈','times':'×','lfloor':'⌊','rfloor':'⌋','%':'%','cdot':'·','ldots':'…'}
    functions={'max','min','ln','log','cat','brand','product','clip','floor'}

    def __init__(self,s):self.s=s.strip();self.i=0

    def skip(self):
        while self.i<len(self.s) and self.s[self.i].isspace():self.i+=1

    def group_raw(self):
        self.skip()
        assert self.s[self.i]=='{',(self.s,self.i)
        self.i+=1;start=self.i;depth=1
        while depth:
            c=self.s[self.i];self.i+=1
            if c=='{':depth+=1
            if c=='}':depth-=1
        return self.s[start:self.i-1]

    def group(self):return Math(self.group_raw()).parse()

    def arg(self):
        self.skip()
        if self.s[self.i]=='{':return self.group()
        return [self.atom()]

    def matrix(self,raw,cases=False):
        rows=re.split(r'\\\\\s*',raw)
        matrix=el('m:m');pr=el('m:mPr');mcs=el('m:mcs')
        count=max(len(row.split('&')) for row in rows)
        mc=el('m:mc');mcp=el('m:mcPr');mcp.append(el('m:count',val=count));mcp.append(el('m:mcJc',val='left'));mc.append(mcp);mcs.append(mc);pr.append(mcs);matrix.append(pr)
        for row in rows:
            mr=el('m:mr')
            for part in row.split('&'):
                e=el('m:e');e.extend(Math(part).parse());mr.append(e)
            matrix.append(mr)
        if not cases:return matrix
        n=el('m:d');p=el('m:dPr');p.append(el('m:begChr',val='{'));p.append(el('m:endChr',val=''));n.append(p)
        e=el('m:e');e.append(matrix);n.append(e);return n

    def atom(self):
        self.skip();c=self.s[self.i]
        if c=='{':
            n=el('m:box');e=el('m:e');e.extend(self.group());n.append(e);return n
        if c=='\\':
            self.i+=1
            match=re.match(r'[A-Za-z]+|.',self.s[self.i:]);cmd=match[0];self.i+=len(cmd)
            if cmd in ['left','right','displaystyle']:return self.atom()
            if cmd in ['quad','qquad',',',' ',';']:return mt(' ' if cmd!= 'qquad' else '   ',True)
            if cmd=='\\':return mt(' ',True)
            if cmd in self.symbols:return mt(self.symbols[cmd])
            if cmd in self.functions:return mt(cmd,True)
            if cmd in ['text','operatorname','mathbf']:
                value=self.group_raw()
                return mt(value,True)
            if cmd in ['frac','dfrac']:
                n=el('m:f');a=el('m:num');a.extend(self.arg());b=el('m:den');b.extend(self.arg());n.extend([a,b]);return n
            if cmd=='bar':
                n=el('m:acc');p=el('m:accPr');p.append(el('m:chr',val='̅'));n.append(p);e=el('m:e');e.extend(self.arg());n.append(e);return n
            if cmd=='substack':return self.matrix(self.group_raw())
            if cmd=='sum':
                n=el('m:nary');p=el('m:naryPr');p.append(el('m:chr',val='∑'));p.append(el('m:limLoc',val='subSup'));n.append(p)
                sub,sup=[],[]
                while True:
                    self.skip()
                    if self.i>=len(self.s) or self.s[self.i] not in '_^':break
                    kind=self.s[self.i];self.i+=1
                    if kind=='_':sub=self.arg()
                    else:sup=self.arg()
                if not sup:p.append(el('m:supHide',val='1'))
                for kind,items in [('sub',sub),('sup',sup),('e',[])]:
                    ch=el('m:'+kind);ch.extend(items or [mt('')]);n.append(ch)
                return n
            if cmd=='begin':
                kind=self.group_raw();assert kind=='cases',kind
                end=self.s.index(r'\end{cases}',self.i);raw=self.s[self.i:end];self.i=end+len(r'\end{cases}')
                return self.matrix(raw,True)
            raise ValueError(('Unknown math command',cmd,self.s))
        self.i+=1
        return mt('−' if c=='-' else c)

    def parse(self):
        result=[]
        while True:
            self.skip()
            if self.i>=len(self.s):break
            n=self.atom();sub=sup=None
            while True:
                self.skip()
                if self.i>=len(self.s) or self.s[self.i] not in '_^':break
                kind=self.s[self.i];self.i+=1;value=self.arg()
                if kind=='_':sub=value
                else:sup=value
            if sub is not None or sup is not None:
                wrap=el('m:sSubSup' if sub is not None and sup is not None else 'm:sSub' if sub is not None else 'm:sSup')
                e=el('m:e');e.append(n);wrap.append(e)
                for tag,items in [('sub',sub),('sup',sup)]:
                    if items is not None:
                        x=el('m:'+tag);x.extend(items);wrap.append(x)
                n=wrap
            result.append(n)
        return result


def math(s):
    n=el('m:oMath');n.extend(Math(s).parse());return n


def run(s,bold=False,italic=False,size=26):
    r=el('w:r');pr=el('w:rPr');pr.append(el('w:rFonts',ascii='Times New Roman',hAnsi='Times New Roman',eastAsia='Times New Roman',cs='Times New Roman'))
    pr.append(el('w:sz',val=size));pr.append(el('w:szCs',val=size))
    if bold:pr.append(el('w:b'))
    if italic:pr.append(el('w:i'))
    r.append(pr);t=el('w:t');t.set('{http://www.w3.org/XML/1998/namespace}space','preserve');t.text=s;r.append(t);return r


def inline(p,s,size=26):
    pattern=r'(\\\(.*?\\\)|\*\*.*?\*\*)'
    for part in re.split(pattern,s):
        if not part:continue
        if part.startswith(r'\('):p.append(math(part[2:-2]))
        elif part.startswith('**'):
            start=len(p);inline(p,part[2:-2],size)
            for r in list(p)[start:]:
                if r.tag=='{'+W+'}r':r.find('{'+W+'}rPr').append(el('w:b'))
        else:p.append(run(part.replace(r'\%','%'),size=size))


def para(s='',style=None,bold=False,caption=False):
    p=el('w:p');pr=el('w:pPr')
    if style:pr.append(el('w:pStyle',val=style))
    if bold or caption:pr.append(el('w:keepNext'))
    pr.append(el('w:widowControl'))
    if caption or bold:
        pr.append(el('w:ind',firstLine='0'));pr.append(el('w:spacing',before='100' if bold else '60',after='60',line='312',lineRule='auto'))
    p.append(pr)
    if bold:p.append(run(s,True))
    else:inline(p,s)
    return p


def equation(s):
    match=re.search(r'\\tag\{([^}]+)\}',s);number=match[1] if match else None
    s=re.sub(r'\\tag\{[^}]+\}','',s).strip()
    # Split paired long equations onto separate lines while preserving their shared number.
    parts=s.split(r'\qquad') if len(s)>100 and r'\qquad' in s else [s]
    result=[]
    for i,part in enumerate(parts):
        p=el('w:p');pr=el('w:pPr');pr.append(el('w:ind',firstLine='0'));pr.append(el('w:keepLines'))
        pr.append(el('w:spacing',before='80',after='80',line='360',lineRule='auto'))
        tabs=el('w:tabs');tabs.append(el('w:tab',val='center',pos='4300'));tabs.append(el('w:tab',val='right',pos='9071'));pr.append(tabs);p.append(pr)
        r=el('w:r');r.append(el('w:tab'));p.append(r);p.append(math(part.strip().rstrip(',')))
        if number and i==len(parts)-1:
            r=el('w:r');r.append(el('w:tab'));p.append(r);p.append(run('('+number+')',size=24))
        result.append(p)
    return result


def table(lines):
    rows=[[v.strip() for v in l.strip().strip('|').split('|')] for l in lines]
    rows=[r for r in rows if not all(re.fullmatch(r':?-+:?',v.replace(' ','')) for v in r)]
    count=len(rows[0]);widths={3:[2000,3650,3421],4:[1150,2900,1250,3771],2:[3000,6071]}.get(count,[9071//count]*count)
    t=el('w:tbl');pr=el('w:tblPr');pr.append(el('w:tblW',w='9071',type='dxa'));pr.append(el('w:tblLayout',type='fixed'))
    borders=el('w:tblBorders')
    for side in ['top','left','bottom','right','insideH','insideV']:borders.append(el('w:'+side,val='single',sz='4',color='8B98A5'))
    pr.append(borders);t.append(pr);grid=el('w:tblGrid')
    for width in widths:grid.append(el('w:gridCol',w=width))
    t.append(grid)
    for ri,row in enumerate(rows):
        tr=el('w:tr');rp=el('w:trPr');rp.append(el('w:cantSplit'))
        if ri==0:rp.append(el('w:tblHeader'))
        tr.append(rp)
        for ci,value in enumerate(row):
            tc=el('w:tc');cp=el('w:tcPr');cp.append(el('w:tcW',w=widths[ci],type='dxa'));cp.append(el('w:vAlign',val='center'))
            if ri==0:cp.append(el('w:shd',fill='E7EEF7'))
            tc.append(cp);p=el('w:p');pp=el('w:pPr');pp.append(el('w:ind',firstLine='0'));pp.append(el('w:spacing',before='40',after='40',line='264',lineRule='auto'));p.append(pp)
            inline(p,value,size=24)
            if ri==0:
                for r in p.findall('{'+W+'}r'):r.find('{'+W+'}rPr').append(el('w:b'))
            tc.append(p);tr.append(tc)
        t.append(tr)
    return t


REFERENCES=[
('Burke, R. (2002). Hybrid recommender systems: Survey and experiments. User Modeling and User-Adapted Interaction, 12, 331–370. https://doi.org/10.1023/A:1021240730564','10.1023/A:1021240730564'),
('Carbonell, J., & Goldstein, J. (1998). The use of MMR, diversity-based reranking for reordering documents and producing summaries. In Proceedings of the 21st Annual International ACM SIGIR Conference on Research and Development in Information Retrieval (pp. 335–336). ACM. https://doi.org/10.1145/290941.291025','10.1145/290941.291025'),
('Ding, Y., & Li, X. (2005). Time weight collaborative filtering. In Proceedings of the 14th ACM International Conference on Information and Knowledge Management (pp. 485–492). ACM. https://doi.org/10.1145/1099554.1099689','10.1145/1099554.1099689'),
('Herlocker, J. L., Konstan, J. A., Terveen, L. G., & Riedl, J. T. (2004). Evaluating collaborative filtering recommender systems. ACM Transactions on Information Systems, 22(1), 5–53. https://doi.org/10.1145/963770.963772','10.1145/963770.963772'),
('Hu, Y., Koren, Y., & Volinsky, C. (2008). Collaborative filtering for implicit feedback datasets. In Proceedings of the 2008 Eighth IEEE International Conference on Data Mining (pp. 263–272). IEEE. https://doi.org/10.1109/ICDM.2008.22','10.1109/ICDM.2008.22'),
('Hyndman, R. J., & Fan, Y. (1996). Sample quantiles in statistical packages. The American Statistician, 50(4), 361–365. https://doi.org/10.1080/00031305.1996.10473566','10.1080/00031305.1996.10473566'),
('Jøsang, A., & Haller, J. (2007). Dirichlet reputation systems. In Proceedings of the Second International Conference on Availability, Reliability and Security (pp. 112–119). IEEE. https://doi.org/10.1109/ARES.2007.71','10.1109/ARES.2007.71'),
('Ludewig, M., & Jannach, D. (2018). Evaluation of session-based recommendation algorithms [Preprint]. arXiv. https://arxiv.org/abs/1803.09587','arxiv.org/abs/1803.09587')]


def text(n):return ''.join(x.firstChild.data for x in n.getElementsByTagName('w:t') if x.firstChild)


def main():
    QA.mkdir(parents=True,exist_ok=True)
    original=TARGET.read_bytes();digest=hashlib.sha256(original).hexdigest()
    backup=QA/'before-section-25.docx'
    if not backup.exists():backup.write_bytes(original)
    with ZipFile(TARGET) as z:
        package={i.filename:(i,z.read(i.filename)) for i in z.infolist()}
    dom=D.parseString(package['word/document.xml'][1]);body=dom.getElementsByTagName('w:body')[0]
    blocks=[x for x in body.childNodes if x.nodeType==x.ELEMENT_NODE]
    def style(n):
        st=n.getElementsByTagName('w:pStyle');return st[0].getAttribute('w:val') if st else ''
    start=next(i for i,n in enumerate(blocks) if text(n)=='2.5. Thiết kế hệ thống gợi ý sản phẩm' and style(n)=='Heading2')
    end=next(i for i,n in enumerate(blocks[start+1:],start+1) if text(n)=='2.6. Thiết kế giao diện hệ thống' and style(n)=='Heading2')
    old=blocks[start:end];unchanged_before=[n.toxml() for n in blocks[:start]]
    unchanged_after=[n.toxml() for n in blocks[end:]]
    headings={text(n):n.cloneNode(True) for n in old if style(n) in ['Heading2','Heading3']}
    images=[n.cloneNode(True) for n in old if n.getElementsByTagName('w:drawing')]
    assert len(images)==1
    captions=[n for n in old if text(n).startswith('Bảng ') and style(n)=='Caption']
    first_table=int(re.match(r'Bảng (\d+)',text(captions[0]))[1])
    table_number=first_table;figure_number=11
    def import_et(node):
        return dom.importNode(D.parseString(E.tostring(node,encoding='utf-8')).documentElement,True)
    def caption(value,kind):
        nonlocal table_number,figure_number
        num=table_number if kind=='Bảng' else figure_number
        if kind=='Bảng':table_number+=1
        else:figure_number+=1
        tail=re.sub(r'^(Bảng|Hình) 2\.x\.\s*','',value)
        p=para('',style='Caption',caption=True)
        p.append(run(kind+' ',italic=True,size=24))
        for typ in ['begin','instruction','separate','value','end']:
            r=el('w:r')
            if typ in ['begin','separate','end']:r.append(el('w:fldChar',fldCharType=typ))
            elif typ=='instruction':q=el('w:instrText');q.text=' SEQ '+kind+' \\* ARABIC ';r.append(q)
            else:q=el('w:t');q.text=str(num);r.append(q)
            p.append(r)
        p.append(run('. '+tail,italic=True,size=24));return p
    raw=SOURCE.read_text(encoding='utf-8')
    for a,b in [(r'\\(',r'\('),(r'\\)',r'\)'),(r'\\[',r'\['),(r'\\]',r'\]'),(r'\_', '_'),(r'\\,',r'\,'),(r'\\%',r'\%')]:raw=raw.replace(a,b)
    raw=raw.replace('\\\\\\ ','\\\\ ')
    lines=raw.splitlines();new=[];i=0;display=0;used_image=False
    while i<len(lines):
        line=lines[i].strip();i+=1
        if not line:continue
        if line.startswith('## ' ) or line.startswith('### '):
            name=re.sub(r'^#+\s*','',line)
            if name in headings:new.append(headings[name])
            else:new.append(import_et(para(name,style='Heading3' if line.startswith('###') else 'Heading2')))
        elif line.startswith('|'):
            batch=[line]
            while i<len(lines) and lines[i].strip().startswith('|'):batch.append(lines[i].strip());i+=1
            new.append(import_et(table(batch)))
        elif r'\[' in line:
            for expr in re.findall(r'\\\[(.*?)\\\]',line):
                for p in equation(expr):new.append(import_et(p));display+=1
        elif line.startswith('**') and line.endswith('**'):new.append(import_et(para(line[2:-2],bold=True)))
        elif line.startswith('*Bảng '):new.append(import_et(caption(line.strip('*'),'Bảng')))
        elif line.startswith('*Hình '):
            value=line.strip('*')
            if 'hai tầng' in value:figure_number=11;new.append(import_et(caption(value,'Hình')))
            else:new.append(import_et(para(value.replace('Hình 2.x. ','Hình dự kiến. '),style='Caption',caption=True)))
        elif '[Chèn hình:' in line:
            if 'hai tầng' in line:new.extend(images);used_image=True
            else:new.append(import_et(para(line.strip('*'))))
        else:new.append(import_et(para(line)))
    assert used_image and display>=24,(used_image,display)
    anchor=blocks[end]
    for n in old:body.removeChild(n)
    for n in new:body.insertBefore(n,anchor)
    # Add only missing scholarly references; existing references and numbering remain intact.
    existing_text='\n'.join(text(n) for n in blocks[end:])
    appendix=next(n for n in blocks[end:] if text(n)=='PHỤ LỤC')
    added=[]
    for value,key in REFERENCES:
        if key in existing_text:continue
        p=para('');pr=p.find('{'+W+'}pPr');pr.append(el('w:ind',left='567',hanging='567'))
        italic_titles=['User Modeling and User-Adapted Interaction, 12','Proceedings of the 21st Annual International ACM SIGIR Conference on Research and Development in Information Retrieval','Proceedings of the 14th ACM International Conference on Information and Knowledge Management','ACM Transactions on Information Systems, 22','Proceedings of the 2008 Eighth IEEE International Conference on Data Mining','The American Statistician, 50','Proceedings of the Second International Conference on Availability, Reliability and Security','Evaluation of session-based recommendation algorithms']
        title=next((title for title in italic_titles if title in value),None)
        if title:
            before,after=value.split(title,1);p.extend([run(before),run(title,italic=True),run(after)])
        else:p.append(run(value))
        body.insertBefore(import_et(p),appendix);added.append(key)
    after=[n for n in body.childNodes if n.nodeType==n.ELEMENT_NODE]
    # The only out-of-section additions are the new bibliography entries.
    assert [n.toxml() for n in after[:start]]==unchanged_before
    remaining=after[start+len(new):]
    assert [n.toxml() for n in remaining if not any(k in text(n) for k in added)]==unchanged_after
    docxml=dom.toxml(encoding='utf-8')
    root=E.fromstring(docxml)
    section=new
    raw_new=''.join(n.toxml() for n in section)
    leftovers=[text(n) for n in section if re.search(r'\\(?:frac|tag|begin|lambda|Delta)|\\\[|\\\(',text(n))]
    assert not leftovers,leftovers
    candidate=QA/'report-section-25-candidate.docx'
    with ZipFile(candidate,'w',ZIP_DEFLATED) as out:
        for name,(info,data) in package.items():out.writestr(info,docxml if name=='word/document.xml' else data)
    with ZipFile(candidate) as z:
        assert z.testzip() is None
        for name,(info,data) in package.items():
            if name!='word/document.xml':assert z.read(name)==data,name
        for name in z.namelist():
            if name.endswith('.xml'):E.fromstring(z.read(name))
    result=dict(source=str(SOURCE),target=str(TARGET),candidate=str(candidate),original_sha256=digest,
                source_sha256=hashlib.sha256(SOURCE.read_bytes()).hexdigest(),display_equations=display,
                total_math_objects=raw_new.count('<m:oMath>'),tables=len([n for n in section if n.tagName.endswith(':tbl')]),
                preserved_images=len(images),figure_placeholders=2,scholarly_references_added=len(added),outside_content_preserved=True)
    (QA/'edit-validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))


if __name__=='__main__':main()
