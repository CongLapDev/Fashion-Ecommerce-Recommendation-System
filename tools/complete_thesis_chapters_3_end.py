"""Patch only the report body from chapter 3 onward; retain earlier XML verbatim."""
from pathlib import Path
from zipfile import ZipFile
import copy
import hashlib
import json
import re
import xml.etree.ElementTree as E
from xml.parsers import expat

ROOT = Path(__file__).resolve().parents[1]
QA = ROOT / 'backups/thesis-chapters-3-end-20261121'
SOURCE = ROOT / 'deliverables/Bao_cao_do_an_HCL_Fashion_Hoan_chinh_20261110.docx'
W = 'http://schemas.openxmlformats.org/wordprocessingml/2006/main'
M = 'http://schemas.openxmlformats.org/officeDocument/2006/math'
E.register_namespace('w', W)
E.register_namespace('m', M)
def tag(s): return '{'+W+'}'+s
def node(s, **attrs): return E.Element(tag(s), {tag(k):str(v) for k,v in attrs.items()})
def text_of(n): return ''.join(t.text or '' for t in n.iter(tag('t')))
def digest(b): return hashlib.sha256(b).hexdigest()

def run(text, bold=False, size=None):
    r=node('r')
    if bold or size:
        pr=node('rPr'); r.append(pr)
        if bold: pr.append(node('b'))
        if size: pr.extend([node('sz', val=size),node('szCs',val=size)])
    t=node('t');t.set('{http://www.w3.org/XML/1998/namespace}space','preserve');t.text=text;r.append(t)
    return r

def para(text='', style='Normal', center=False, keep=False):
    p=node('p');pr=node('pPr');p.append(pr);pr.append(node('pStyle',val=style))
    if center:pr.append(node('jc',val='center'))
    if keep:pr.append(node('keepNext'))
    pr.append(node('widowControl'))
    p.append(run(text));return p

counts={'Hình':0,'Bảng':0}
caption_chapter='3'
def caption(kind,title,chapter=None):
    chapter=chapter or caption_chapter
    counts[kind]+=1
    p=para('', 'hinh' if kind=='Hình' else 'Caption', center=True, keep=kind=='Bảng')
    p.remove(p[-1]);p.append(run(kind+' '+chapter+'.'))
    rr=node('r');ff=node('fldChar',fldCharType='begin');rr.append(ff);p.append(rr)
    rr=node('r');i=node('instrText');i.set('{http://www.w3.org/XML/1998/namespace}space','preserve')
    i.text=' SEQ '+kind+(' \\r 1 ' if counts[kind]==1 else ' \\n ');rr.append(i);p.append(rr)
    rr=node('r');rr.append(node('fldChar',fldCharType='separate'));p.append(rr)
    p.append(run(str(counts[kind])))
    rr=node('r');rr.append(node('fldChar',fldCharType='end'));p.append(rr)
    p.append(run(': '+title));return p

def figure(title):
    p=para('');pr=p.find(tag('pPr'));pr.append(node('keepNext'))
    pr.append(node('spacing',before=0,after=0,line=1800,lineRule='exact'))
    return [p,caption('Hình',title)]

def table(title,rows):
    width=9071;n=len(rows[0]);widths=[width//n]*n;widths[-1]+=width-sum(widths)
    tbl=node('tbl');pr=node('tblPr');tbl.append(pr)
    pr.append(node('tblW',w=width,type='dxa'));pr.append(node('tblLayout',type='fixed'))
    borders=node('tblBorders')
    for s in ['top','left','bottom','right','insideH','insideV']:borders.append(node(s,val='single',sz=4,color='808080'))
    pr.append(borders)
    margins=node('tblCellMar')
    for s in ['top','bottom']:margins.append(node(s,w=70,type='dxa'))
    for s in ['left','right']:margins.append(node(s,w=80,type='dxa'))
    pr.append(margins);grid=node('tblGrid');tbl.append(grid)
    for v in widths:grid.append(node('gridCol',w=v))
    for rid,row in enumerate(rows):
        assert len(row)==n,(title,row)
        tr=node('tr');tbl.append(tr);rp=node('trPr');tr.append(rp);rp.append(node('cantSplit'))
        if rid==0:rp.append(node('tblHeader'))
        for value,v in zip(row,widths):
            tc=node('tc');tr.append(tc);cp=node('tcPr');tc.append(cp);cp.append(node('tcW',w=v,type='dxa'))
            if rid==0:cp.append(node('shd',fill='E7E6E6',val='clear'))
            p=para();p.remove(p[-1]);pp=p.find(tag('pPr'));pp.append(node('ind',firstLine=0))
            pp.append(node('spacing',before=0,after=0,line=240,lineRule='auto'));pp.append(node('jc',val='left'))
            if rid in (0,1,len(rows)-2):pp.append(node('keepNext'))
            p.append(run(value,rid==0,23));tc.append(p)
    return [caption('Bảng',title),tbl,para('')]

def equation(text):
    from insert_thesis_section_25 import Math
    p=para('',center=True);p.remove(p[-1]);p.find(tag('pPr')).append(node('ind',firstLine=0))
    om=E.Element('{'+M+'}oMath');om.extend(Math(text).parse());p.append(om);return p

def main():
    global caption_chapter
    backup=QA/'before-chapter-3.docx';assert backup.exists()
    assert digest(SOURCE.read_bytes())==digest(backup.read_bytes()),'Source changed since the backup; inspect before replacing.'
    with ZipFile(backup) as z:package={i.filename:(i,z.read(i.filename)) for i in z.infolist()}
    raw=package['word/document.xml'][1];root=E.fromstring(raw);body=root.find(tag('body'));children=list(body)
    start=next(i for i,n in enumerate(children) if text_of(n).startswith('CHƯƠNG 3.') and n.find(tag('pPr')+'/'+tag('pStyle')) is not None and n.find(tag('pPr')+'/'+tag('pStyle')).get(tag('val'))=='Heading1')
    assert start==905
    oldheads={text_of(n):n for n in children[start:] if n.find(tag('pPr')+'/'+tag('pStyle')) is not None and n.find(tag('pPr')+'/'+tag('pStyle')).get(tag('val'),'').startswith('Heading')}
    offsets=[];depth=0;parser=expat.ParserCreate()
    def begin(name,attrs):
        nonlocal depth
        depth+=1
        if depth==3:offsets.append(parser.CurrentByteIndex)
    def end(name):
        nonlocal depth
        depth-=1
    parser.StartElementHandler=begin;parser.EndElementHandler=end;parser.Parse(raw,True)
    assert len(offsets)==len(children)
    prefix=raw[:offsets[start]];suffix=raw[offsets[-1]:]
    out=[];lines=(QA/'chapter-3-end-content.txt').read_text(encoding='utf-8').splitlines();idx=0
    while idx<len(lines):
        s=lines[idx].strip();idx+=1
        if not s:continue
        if s.startswith('@H'):
            level,title=s[2:].split(' ',1)
            if title.startswith('Phụ lục B.'):
                caption_chapter='B';counts['Bảng']=0
            elif title.startswith('Phụ lục C.'):
                caption_chapter='C';counts['Bảng']=0
            if title in oldheads:out.append(copy.deepcopy(oldheads[title]))
            else:out.append(para(title,'Heading'+level,center=level=='1'))
        elif s.startswith('@F '):out.extend(figure(s[3:]))
        elif s.startswith('@Q '):out.append(equation(s[3:]))
        elif s.startswith('@T '):
            rows=[]
            while lines[idx].strip()!='@END':rows.append([v.strip() for v in lines[idx].split('|')]);idx+=1
            idx+=1;out.extend(table(s[3:],rows))
        elif s=='@REFERENCES':
            out.append(copy.deepcopy(children[1062]))
            out.append(para('Các tài liệu dưới đây bao gồm các nguồn đã sử dụng trong phần cơ sở lý thuyết, thiết kế và triển khai. Số thứ tự [1]–[19] được giữ để đối chiếu với các trích dẫn ở các chương trước; các nghiên cứu học thuật tiếp tục được ghi theo tác giả và năm. Các tài liệu trực tuyến về công nghệ được sử dụng để giải thích nguyên tắc, còn phiên bản triển khai được xác định từ cấu hình của hệ thống.'))
            out.extend(copy.deepcopy(children[1064:1091]))
        elif s=='@APPENDIX_A':
            out.append(copy.deepcopy(children[1091]));a=copy.deepcopy(children[1092:1134])
            a[1]=para('Phụ lục này trình bày danh mục 38 bảng ứng dụng và cấu trúc chi tiết của chín bảng tiêu biểu. Số cột thể hiện cấu trúc lưu trữ, không phải số bản ghi. Các đối tượng dạng view phục vụ truy vấn và bảng lịch sử phiên bản lược đồ được phân biệt với bảng ứng dụng khi xác định phạm vi dữ liệu.')
            ai=0
            for j,n in enumerate(a):
                if n.tag==tag('p') and text_of(n).startswith('Bảng '):
                    ai+=1;title=text_of(n).split('. ',1)[-1];a[j]=para('Bảng A.'+str(ai)+': '+title,'Caption',center=True,keep=True)
            out.extend(a)
        else:out.append(para(s))
    # A table-ending document still needs a trailing paragraph; keep it from
    # creating an otherwise empty page when the table reaches the lower margin.
    if out[-1].tag==tag('p') and not text_of(out[-1]):
        p=out[-1];pr=p.find(tag('pPr'))
        pr.append(node('spacing',before=0,after=0,line=20,lineRule='exact'))
        rp=node('rPr');rp.append(node('sz',val=2));rp.append(node('szCs',val=2));pr.append(rp)
        for rr in list(p)[1:]:p.remove(rr)
        p.append(run('',size=2))
    newraw=prefix+b''.join(E.tostring(n,encoding='utf-8') for n in out)+suffix
    E.fromstring(newraw)
    candidate=QA/'report-chapters-3-end-candidate.docx'
    with ZipFile(candidate,'w') as z:
        for name,(info,data) in package.items():z.writestr(info,newraw if name=='word/document.xml' else data)
    with ZipFile(candidate) as z:
        assert z.testzip() is None
        for name,(info,data) in package.items():
            if name!='word/document.xml':assert z.read(name)==data,name
        assert z.read('word/document.xml').startswith(prefix)
    tail='\n'.join(text_of(n) for n in out)
    (QA/'new-tail-readable.txt').write_text(tail,encoding='utf-8')
    result={'candidate':str(candidate),'original_sha256':digest(backup.read_bytes()),'candidate_sha256':digest(candidate.read_bytes()),'prefix_bytes':len(prefix),'prefix_sha256':digest(prefix),'pre_chapter_3_xml_unchanged':True,'all_other_package_parts_unchanged':True,'final_section_unchanged':True,'new_body_blocks':len(out),'figure_placeholders':counts['Hình'],'chapter_3_tables':sum(1 for n in out if text_of(n).startswith('Bảng 3.')),'native_equations_in_new_tail':sum(1 for n in out for m in n.iter('{'+M+'}oMath')),'heading_count':sum(1 for n in out if n.find(tag('pPr')+'/'+tag('pStyle')) is not None and n.find(tag('pPr')+'/'+tag('pStyle')).get(tag('val'),'').startswith('Heading'))}
    (QA/'edit-validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8');print(json.dumps(result,ensure_ascii=False))

if __name__=='__main__':main()
