# -*- coding: utf-8 -*-
"""Validate in Microsoft Word; keep the PDF strictly as an internal QA artifact."""
from pathlib import Path
import json,time
import pythoncom,win32com.client

ROOT=Path(__file__).resolve().parents[1]
BASE=ROOT/'backups/final-thesis-20261110'
OUT=ROOT/'deliverables/Bao_cao_do_an_HCL_Fashion_Hoan_chinh_20261110.docx'
pythoncom.CoInitialize()
word=doc=None
try:
    word=win32com.client.DispatchEx('Word.Application');word.Visible=False;word.DisplayAlerts=0;word.AutomationSecurity=3
    print('WORD_STARTED',flush=True)
    doc=word.Documents.Open(str(OUT),ConfirmConversions=False,ReadOnly=False,AddToRecentFiles=False,Visible=False)
    print('DOCUMENT_OPENED',flush=True)
    doc.ActiveWindow.View.ShowFieldCodes=False
    # Equations are explicit OMML fractions, sums, subscripts and powers.
    # Do not reparse them as linear UnicodeMath.
    doc.Fields.Update()
    for toc in doc.TablesOfContents:toc.Update()
    for tof in doc.TablesOfFigures:tof.Update()
    doc.Repaginate()
    for toc in doc.TablesOfContents:toc.UpdatePageNumbers()
    doc.Save()
    result=dict(wordOpen='PASS',pages=doc.ComputeStatistics(2),images=doc.InlineShapes.Count,tables=doc.Tables.Count,comments=doc.Comments.Count,equations=doc.OMaths.Count,toc=doc.TablesOfContents.Count,figureLists=doc.TablesOfFigures.Count,sections=doc.Sections.Count)
    result['imagePages']=[doc.InlineShapes(i).Range.Information(3) for i in range(1,doc.InlineShapes.Count+1)]
    result['equationPages']=[doc.OMaths(i).Range.Information(3) for i in range(1,doc.OMaths.Count+1)]
    print(json.dumps(result),flush=True)
    (BASE/'word-validation.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
    doc.ExportAsFixedFormat(str(BASE/'qa-preview.pdf'),17,False)
    print('INTERNAL_PREVIEW_SAVED',flush=True)
finally:
    if doc is not None:doc.Close(SaveChanges=False)
    if word is not None:word.Quit()
    pythoncom.CoUninitialize()
