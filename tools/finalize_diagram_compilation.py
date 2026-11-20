"""Paginate and visually verify the diagram collection using Microsoft Word."""
from pathlib import Path
import argparse
import json
import pythoncom
import win32com.client

ROOT = Path(__file__).resolve().parents[1]
EVIDENCE = ROOT/'backups/diagram-compilation'
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--output', type=Path, default=ROOT/'deliverables/Tong_hop_bieu_do_phan_tich_thiet_ke_HCL_Fashion.docx')
path = parser.parse_args().output.resolve()
pythoncom.CoInitialize()
word = document = None
try:
    word = win32com.client.DispatchEx('Word.Application')
    word.Visible = False
    word.DisplayAlerts = 0
    word.AutomationSecurity = 3
    print('WORD_STARTED', flush=True)
    document = word.Documents.Open(FileName=str(path), ConfirmConversions=False,
                                   ReadOnly=False, AddToRecentFiles=False, Visible=False)
    print('DOCUMENT_OPENED', flush=True)
    document.Fields.Update()
    for toc in document.TablesOfContents:
        toc.Update()
    document.Repaginate()
    for toc in document.TablesOfContents:
        toc.UpdatePageNumbers()
    image_pages = [document.InlineShapes(i).Range.Information(3)
                   for i in range(1, document.InlineShapes.Count+1)]
    result = {'wordOpen': 'PASS', 'wordVersion': str(word.Version),
              'pages': document.ComputeStatistics(2),
              'images': document.InlineShapes.Count,
              'toc': document.TablesOfContents.Count,
              'sections': document.Sections.Count, 'imagePages': image_pages}
    assert result['images'] == 85
    assert result['toc'] == 1
    assert len(set(image_pages)) == 85
    document.Save()
    print(json.dumps(result), flush=True)
    document.ExportAsFixedFormat(OutputFileName=str(EVIDENCE/'preview.pdf'),
                                 ExportFormat=17, OpenAfterExport=False)
    (EVIDENCE/'word-validation.json').write_text(json.dumps(result, indent=2), encoding='utf-8')
    print('PDF_EXPORTED', flush=True)
finally:
    if document is not None:
        document.Close(SaveChanges=False)
    if word is not None:
        word.Quit()
    pythoncom.CoUninitialize()
