/* The PDF viewer's extras (R111-110, 132, 133; the author's answers of 2026-12-11): copy a page, night
   reading and presentation.
   - Copy a page: Ctrl+C with nothing selected, or "Copy page" in a page's menu (a right click on a
     page; the selection's menu has it too). It copies the page in the position label, as a picture.
   - Night reading: the pill's moon. The pages' lightness inverts; the pictures in them stay as they
     are, a scan included (the worker knows where each picture is drawn). Remembered across files.
   - Presentation: the pill's button or F5. The whole screen, one page at a time, nothing else on it;
     →, Space, Page Down and a click go on, ←, Shift+Space and Page Up go back, Home and End jump,
     Esc leaves on the page shown. A still pointer is hidden with the controls; moving the mouse
     shows them for 2.5 s, as fullscreen's chrome: ‹, the page's number, ›, and Exit, because Esc
     alone is not something everyone knows (the author, 2026-12-11). They stay while the pointer
     is on them. A turn by key shows them for the same 2.5 s. */
Object.assign(icons,{
  night:'<path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5Z"/>',
  present:'<rect x="3" y="4" width="18" height="13" rx="2"/><path d="M12 17v3m-4 0h8"/><path d="m10.5 8.5 4 2-4 2Z" fill="currentColor"/>'
});
let pdfNight=false,presentTimer=null;
/* Silent, as a photo's copy is in the app; only a failure says so ("The page could not be copied."). */
function copyPage(){closeMenu();}
function pageMenu(x,y){
  openMenu(x,y,[{label:'Copy page',action:'pdf-copy-page',key:'Ctrl+C'}]);
}
/* The selection's menu gains Copy page, without a key: Ctrl+C copies the selected text. */
selectionMenu=function(){
  const span=$('#pdf-view .pdf-selected');if(!span)return;
  const box=span.getClientRects()[0];
  openMenu(box.left+40,box.bottom+8,[{label:'Copy',action:'pdf-copy',key:'Ctrl+C'},{label:'Find “Revenue”',action:'pdf-find-selection',key:'Ctrl+F'},'-',{label:'Copy page',action:'pdf-copy-page'}]);
};
function renderPresent(){
  const layer=$('#pdf-present');
  // Another file, or the viewer gone, takes the presentation with it (pdfDefaults has none).
  const on=!!pdf.present&&pdfShown()&&!pdf.locked;
  layer.hidden=!on;
  if(!on){layer.replaceChildren();return;}
  const total=PDF_DOCS[pdf.doc].pages;
  layer.innerHTML=`<div class="pdf-present-page ${pdfNight?'night':''}">${pageHtml(pdf.doc,pdf.page)}</div>
    <div class="pdf-present-bar" role="toolbar" aria-label="Presentation">
      <button class="icon-button" data-present="previous" aria-label="Previous page" ${pdf.page===1?'disabled':''}>${icon('chevronLeft')}</button>
      <span class="pdf-present-count">${pdf.page} / ${total}</span>
      <button class="icon-button" data-present="next" aria-label="Next page" ${pdf.page===total?'disabled':''}>${icon('chevronRight')}</button>
      <span class="pdf-present-divider"></span>
      <button class="pdf-present-exit" data-present="exit" data-tip="Exit presentation (Esc)">${icon('close')}<span>Exit</span></button>
    </div>`;
  showPresentControls(pdf.holdLabel?0:CHROME_IDLE_MS);
}
/* Shows the controls and the pointer for [ms], or until the next move when 0 (a scene). */
function showPresentControls(ms){
  const layer=$('#pdf-present');
  layer.classList.remove('idle');clearTimeout(presentTimer);
  if(ms)presentTimer=setTimeout(()=>{if(!layer.querySelector('.pdf-present-bar:hover'))layer.classList.add('idle');else showPresentControls(ms);},ms);
}
function turnPage(to){
  const total=PDF_DOCS[pdf.doc].pages;
  pdf.page=clamp(to,1,total);pdf.holdLabel=false;renderPresent();
}
function present(on){
  pdf.present=on;
  if(!on){renderPresent();scrollToPage(pdf.page);return;}
  closeMenu();closeChromePopover();renderPresent();
}
/* A scene says whether night reading is on; reading on from one file to the next keeps it. */
const baseShowPdf=showPdf;
showPdf=function(doc,options={}){pdfNight=!!options.night;baseShowPdf(doc,options);};
const baseRenderPdf=renderPdf;
renderPdf=function(){
  baseRenderPdf();
  const shown=pdfShown()&&!pdf.locked;
  $('#pdf-view').classList.toggle('night',pdfNight);
  $('#frame-column').classList.toggle('night',pdfNight&&currentMedia().pdf!=null);
  $('#pdf-night').setAttribute('aria-pressed',pdfNight);
  $('#pdf-night').dataset.tip=pdfNight?'Night reading: on':'Night reading';
  renderPresent();
};
Object.assign(PDF_SCENES,{
  'pdf-page-menu':()=>{showPdf('report',{page:4,scene:'pdf-page-menu'});requestAnimationFrame(()=>requestAnimationFrame(()=>{
    const chart=$('#pdf-view .pdf-page[data-page="4"] .pdf-chart')?.getBoundingClientRect();
    if(chart)pageMenu(chart.left+chart.width*.55,chart.top+chart.height*.6);
  }));},
  'pdf-night':()=>showPdf('report',{night:true,scene:'pdf-night'}),
  'pdf-present':()=>showPdf('report',{page:4,present:true,holdLabel:true,scene:'pdf-present'})
});
function initPdfExtras(){
  const pill=$('#pdf-find');
  pill.insertAdjacentHTML('afterend',`<button id="pdf-night" class="icon-button pdf-part" aria-label="Night reading" aria-pressed="false" data-pdf="night" data-tip="Night reading" hidden></button><button id="pdf-present-button" class="icon-button pdf-part" aria-label="Present (F5)" data-pdf="present" data-tip="Present (F5)" hidden></button>`);
  $('#pdf-night').innerHTML=icon('night');$('#pdf-present-button').innerHTML=icon('present');
  $('#app-shell').insertAdjacentHTML('beforeend','<div id="pdf-present" class="pdf-present" role="dialog" aria-label="Presentation" hidden></div>');
  const basePdfAction=pdfAction;
  pdfAction=function(name,node){
    if(name==='night'){pdfNight=!pdfNight;renderPdf();}
    else if(name==='present')present(true);
    else basePdfAction(name,node);
  };
  document.addEventListener('click',event=>{
    if(event.target.closest('[data-action="pdf-copy-page"]')){copyPage();return;}
    const control=event.target.closest('[data-present]')?.dataset.present;
    if(control==='exit'){present(false);return;}
    if(control){turnPage(pdf.page+(control==='next'?1:-1));return;}
    if(pdf.present&&event.target.closest('#pdf-present')&&!event.target.closest('.pdf-present-bar'))turnPage(pdf.page+1);
  });
  $('#pdf-present').addEventListener('pointermove',()=>{pdf.holdLabel=false;showPresentControls(CHROME_IDLE_MS);});
  $('#pdf-view').addEventListener('contextmenu',event=>{
    const page=event.target.closest('.pdf-page');if(!page||event.target.closest('.pdf-selected'))return;
    event.preventDefault();pdf.page=+page.dataset.page;pageMenu(event.clientX,event.clientY);
  });
  document.addEventListener('keydown',event=>{
    if(!pdfShown()||pdf.locked||$('#dialog').open)return;
    const ctrl=event.ctrlKey||event.metaKey;
    if(pdf.present){
      const step={ArrowRight:1,ArrowDown:1,PageDown:1,' ':event.shiftKey?-1:1,ArrowLeft:-1,ArrowUp:-1,PageUp:-1}[event.key];
      if(step||['Home','End','Escape'].includes(event.key)){event.preventDefault();event.stopImmediatePropagation();}
      if(step)turnPage(pdf.page+step);
      else if(event.key==='Home')turnPage(1);
      else if(event.key==='End')turnPage(PDF_DOCS[pdf.doc].pages);
      else if(event.key==='Escape')present(false);
      return;
    }
    if(event.key==='F5'){event.preventDefault();present(true);}
    else if(ctrl&&event.key.toLowerCase()==='c'&&!pdf.select&&!getSelection().toString()){event.preventDefault();copyPage();}
  },true);
}
initPdfExtras();
