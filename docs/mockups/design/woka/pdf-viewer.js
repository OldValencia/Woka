/* The PDF viewer's own parts (R111-002): pages 1–4 across, the page strip, Contents, Find, a text
   selection, the password prompt and the owner-restriction notice. Zoom keeps the photo's presets:
   Fit shows a whole row of pages, Fill fills the width with it, Actual is the page's printed size. */
const PAGE_POINTS=[595,842],PAGE_GAP=16,ACTUAL_WIDTH=PAGE_POINTS[0]*96/72;
function pdfHits(){return pdf.find?[...$('#pdf-view').querySelectorAll('mark.pdf-hit')]:[];}
function markQuery(html,query){
  if(!query)return html;
  // Marks the query in text only, never inside a tag.
  return html.replace(/>([^<]+)</g,(all,text)=>'>'+text.replace(new RegExp(query.replace(/[.*+?^${}()|[\]\\]/g,'\\$&'),'gi'),hit=>`<mark class="pdf-hit">${hit}</mark>`)+'<');
}
const SELECTED_TEXT='Revenue grew by 18 % to 4.2 million euros, with two thirds of it from repeat clients.';
function pagesHtml(){
  const info=PDF_DOCS[pdf.doc];
  let html=Array.from({length:info.pages},(_,i)=>pageHtml(pdf.doc,i+1)).join('');
  // The selection is on page 5, the Revenue section; the same sentence recurs on other pages.
  if(pdf.select){const at=html.indexOf(SELECTED_TEXT,html.indexOf('data-page="5"'));html=html.slice(0,at)+`<span class="pdf-selected">${SELECTED_TEXT}</span>`+html.slice(at+SELECTED_TEXT.length);}
  return `<div class="pdf-pages" style="--across:${pdf.across}">${markQuery(html,pdf.find)}</div>`;
}
function lockHtml(item){
  return `<form class="pdf-lock" data-pdf-form><span class="pdf-lock-icon">${icon('lock')}</span><h2>“${escapeHtml(item.name)}” is protected</h2><p>Enter its password to open it.</p>
    <input type="password" class="pdf-password ${pdf.wrong?'wrong':''}" value="${pdf.wrong?'tax-2024':''}" placeholder="Password" aria-label="Password" aria-invalid="${pdf.wrong}" aria-describedby="pdf-lock-error">
    <p id="pdf-lock-error" class="pdf-lock-error" ${pdf.wrong?'':'hidden'}>Incorrect password. Try again.</p>
    <div class="dialog-actions"><button class="primary" type="submit">Open</button></div></form>`;
}
function renderPdf(){
  const shown=pdfShown(),item=currentMedia(),view=$('#pdf-view'),locked=shown&&pdf.locked;
  document.querySelectorAll('.pdf-part').forEach(node=>node.hidden=!shown||locked);
  // A PDF without an outline offers no Contents (the author, 2026-12-11).
  if(shown&&!(PDF_DOCS[pdf.doc]?.outline||[]).length)$('#pdf-contents').hidden=true;
  // Nothing to size until the password is given.
  if(locked)document.querySelectorAll('.size-part').forEach(node=>node.hidden=true);
  $('#picture').hidden=$('#picture').hidden||!!item.pdf;
  view.hidden=!shown;
  $('#pdf-contents-panel').hidden=!shown||locked||!pdf.contents;
  $('#pdf-find-bar').hidden=!shown||locked||pdf.find===null;
  $('#pdf-notice').hidden=!shown||!pdf.notice;
  $('#pdf-position').hidden=!shown||locked||pdf.find!==null;
  $('#pdf-contents').setAttribute('aria-pressed',pdf.contents);
  $('#enter-editor').toggleAttribute('aria-disabled',!!item.pdf);
  $('#enter-editor').dataset.tip=item.pdf?'The PDF editor comes in the next pass of the prototype.':'Open the editor. The picture stays in view while panels change around it.';
  $('.work-area').classList.toggle('pdf-reading',shown);
  $('.work-area').classList.toggle('pdf-with-contents',shown&&pdf.contents&&!locked);
  if(!shown){view.replaceChildren();return;}
  if(view.dataset.key!==pdfKey()){view.dataset.key=pdfKey();view.innerHTML=locked?lockHtml(item):pagesHtml();}
  if(pdf.notice)$('#pdf-notice').innerHTML=`${icon('shield')}<span>The owner of this PDF restricted ${PDF_DOCS[pdf.doc].restricted}. Woka shows it fully and does not enforce these restrictions.</span><button class="quiet" data-pdf="notice-ok">OK</button>`;
  renderPdfStrip();renderContents();renderFind();layoutPdf();
}
const pdfKey=()=>[pdf.doc,pdf.locked,pdf.wrong,pdf.find,pdf.select,pdf.across].join('|');
function renderPdfStrip(){
  const column=$('#frame-column'),show=pdfShown()&&!pdf.locked&&!pdf.contents;
  if(!currentMedia().pdf)return;
  column.hidden=!show;$('.work-area').classList.toggle('has-frames',show);
  column.classList.toggle('pdf-strip',show);
  if(!show)return;
  const pages=PDF_DOCS[pdf.doc].pages;
  if(column.dataset.doc!==pdf.doc){column.dataset.doc=pdf.doc;column.innerHTML=Array.from({length:pages},(_,i)=>`<button class="frame-thumb page-thumb" data-pdf-page="${i+1}" aria-label="Page ${i+1}">${pageSvg(pdf.doc,i+1)}<span class="page-number">${i+1}</span></button>`).join('');}
  syncPdfPage();
}
function renderContents(){
  const outline=PDF_DOCS[pdf.doc].outline||[],panel=$('#pdf-contents-panel');
  if(panel.hidden)return;
  const current=[...outline].reverse().find(([,,page])=>page<=pdf.page);
  panel.innerHTML=`<div class="pdf-panel-heading"><b>Contents</b><button class="icon-button" data-pdf="contents" aria-label="Close Contents">×</button></div><div class="pdf-toc-list">`+
    (outline.length?outline.map(entry=>{const [level,title,page]=entry;return `<button class="pdf-toc-row level-${level} ${entry===current?'current':''}" data-pdf-page="${page}" aria-current="${entry===current}"><span>${title}</span><span class="pdf-toc-page">${page}</span></button>`;}).join('')
    :'<p class="pdf-panel-empty">This PDF has no contents.</p>')+'</div>';
}
function renderFind(){
  const bar=$('#pdf-find-bar');if(bar.hidden)return;
  const hits=pdfHits(),count=hits.length;
  pdf.findAt=clamp(pdf.findAt,0,Math.max(0,count-1));
  hits.forEach((hit,index)=>hit.classList.toggle('current',index===pdf.findAt));
  const status=!pdf.find?'':count?`${pdf.findAt+1} of ${count}`:'Not found';
  if(!bar.querySelector('input'))bar.innerHTML=`<label class="pdf-find-field">${icon('find')}<input id="pdf-find-input" aria-label="Find in this PDF" placeholder="Find in this PDF" spellcheck="false"></label><span class="pdf-find-count" aria-live="polite"></span><button class="icon-button" data-pdf="find-previous" aria-label="Previous match (Shift+Enter)">${icon('up')}</button><button class="icon-button" data-pdf="find-next" aria-label="Next match (Enter)">${icon('down')}</button><button class="quiet" data-pdf="find-done">Done</button>`;
  const input=$('#pdf-find-input');if(input.value!==pdf.find)input.value=pdf.find;
  bar.querySelector('.pdf-find-count').textContent=status;
  bar.querySelectorAll('[data-pdf^="find-p"],[data-pdf="find-next"]').forEach(node=>node.disabled=count<2);
}
function layoutPdf(){
  const view=$('#pdf-view');if(view.hidden||pdf.locked)return;
  const grid=view.querySelector('.pdf-pages');if(!grid)return;
  const style=getComputedStyle(view),across=pdf.across;
  const width=view.clientWidth-parseFloat(style.paddingLeft)-parseFloat(style.paddingRight);
  const height=view.clientHeight-parseFloat(style.paddingTop)-24;
  const fitWidth=(width-PAGE_GAP*(across-1))/across,fitPage=height*PAGE_POINTS[0]/PAGE_POINTS[1];
  const choice=viewerZoom??'Fit';
  const page={Fit:Math.min(fitWidth,fitPage),Fill:fitWidth,Actual:ACTUAL_WIDTH}[choice]??ACTUAL_WIDTH*choice/100;
  const before=grid.style.getPropertyValue('--page-width');
  grid.style.setProperty('--page-width',`${page}px`);
  // A new page size moves every page: the page or match in view stays in view.
  if(before&&before!==`${page}px`){if(pdf.find)showHit();else scrollToPage(pdf.page);}
  const percent=Math.round(page/ACTUAL_WIDTH*100);
  $('#size-percent').textContent=typeof choice==='string'?`${choice} · ${percent}%`:`${percent}%`;
}
/* The page in view is read from the scroll position only when the user scrolls; a scene sets it. */
function onPdfScroll(){
  const view=$('#pdf-view');if(view.hidden||pdf.locked||pdf.settling)return;
  const pages=[...view.querySelectorAll('.pdf-page')],top=view.scrollTop+parseFloat(getComputedStyle(view).paddingTop);
  const first=pages.find(page=>page.offsetTop+page.offsetHeight>top+8);
  if(first)pdf.page=+first.dataset.page;
  syncPdfPage();renderContents();
}
function syncPdfPage(){
  const view=$('#pdf-view');if(view.hidden)return;
  const total=PDF_DOCS[pdf.doc].pages;
  $('#pdf-position').textContent=`Page ${pdf.page} of ${total}`;
  const column=$('#frame-column');let selected=null;
  column.querySelectorAll('.page-thumb').forEach(thumb=>{const row=Math.floor((+thumb.dataset.pdfPage-1)/pdf.across)===Math.floor((pdf.page-1)/pdf.across);thumb.classList.toggle('selected',row);thumb.setAttribute('aria-current',row);if(row&&!selected)selected=thumb;});
  if(selected)column.scrollTop=clamp(selected.offsetTop-column.clientHeight/2+selected.offsetHeight/2,0,column.scrollHeight-column.clientHeight);
}
function scrollToPage(number){
  const view=$('#pdf-view'),page=view.querySelector(`.pdf-page[data-page="${number}"]`);if(!page)return;
  pdf.page=number;view.scrollTop=page.offsetTop-parseFloat(getComputedStyle(view).paddingTop);syncPdfPage();renderContents();
}
function showHit(){
  const hit=pdfHits()[pdf.findAt];if(!hit)return;renderFind();
  pdf.page=+hit.closest('.pdf-page').dataset.page;
  const view=$('#pdf-view'),box=hit.getBoundingClientRect(),frame=view.getBoundingClientRect();
  view.scrollTop+=box.top-frame.top-frame.height/3;syncPdfPage();
}
function showPdf(doc,options={}){
  // The scene's page is kept aside: the old pages' last scroll event may still arrive.
  pdf={...pdfDefaults(doc),...options,settling:true};viewerZoom=null;$('#pdf-view').dataset.key='';
  const target=pdf.page;
  if(currentScene===doc&&viewerMode&&!libraryShown())syncWokaChrome();else openMedia(doc);
  requestAnimationFrame(()=>{
    pdf.page=target;pdf.settling=false;
    if(pdf.find)showHit();else scrollToPage(target);
    if(pdf.select)selectionMenu();
  });
}
function selectionMenu(){
  const span=$('#pdf-view .pdf-selected');if(!span)return;
  const box=span.getClientRects()[0];
  openMenu(box.left+40,box.bottom+8,[{label:'Copy',action:'pdf-copy',key:'Ctrl+C'},{label:'Find “Revenue”',action:'pdf-find-selection',key:'Ctrl+F'}]);
}
const PDF_SCENES={
  report:()=>showPdf('report'),lease:()=>showPdf('lease'),tax:()=>showPdf('tax'),
  'pdf-2':()=>showPdf('report',{across:2,scene:'pdf-2'}),
  'pdf-4':()=>showPdf('report',{across:4,scene:'pdf-4'}),
  'pdf-contents':()=>showPdf('report',{contents:true,page:5,scene:'pdf-contents'}),
  'pdf-search':()=>showPdf('report',{find:'revenue',findAt:2,scene:'pdf-search'}),
  'pdf-select':()=>showPdf('report',{select:true,page:5,scene:'pdf-select'}),
  'pdf-wrong':()=>showPdf('tax',{wrong:true,scene:'pdf-wrong'})
};
Object.assign(LIBRARY_FOLDER,{documents:PDF_FOLDER,'drop-many':PDF_FOLDER});
Object.assign(LIBRARY_SCENES,{
  documents:()=>showLibrary(PDF_FOLDER),
  'drop-many':()=>{showLibrary(PDF_FOLDER);toast('Several files were dropped. Woka opens one file at a time.');}
});
/* Hooks into the viewer: the chrome, the zoom label, the frame strip, and the scenes' own controls. */
const baseSyncWokaChrome=syncWokaChrome;
syncWokaChrome=function(){
  const item=currentMedia();
  if(item.pdf&&pdf.doc!==item.id){pdf=pdfDefaults(item.id);$('#pdf-view').dataset.key='';}
  baseSyncWokaChrome();renderPdf();
};
const baseMeasurePicture=measurePicture;
measurePicture=function(){baseMeasurePicture();if(pdfShown())layoutPdf();};
const baseRenderFrameStrip=renderFrameStrip;
renderFrameStrip=function(){
  const column=$('#frame-column');
  if(!currentMedia().pdf){if(column.classList.contains('pdf-strip')){column.classList.remove('pdf-strip');column.dataset.doc='';}baseRenderFrameStrip();return;}
  renderPdfStrip();
};
function pdfAction(name,node){
  if(name==='contents'){pdf.contents=!pdf.contents;renderPdf();if(pdf.contents)renderContents();}
  else if(name==='find'){pdf.find=pdf.find??'';renderPdf();$('#pdf-find-input')?.focus();}
  else if(name==='find-done'){pdf.find=null;renderPdf();}
  else if(name==='find-next'||name==='find-previous'){const count=pdfHits().length;if(count){pdf.findAt=(pdf.findAt+(name==='find-next'?1:count-1))%count;showHit();}}
  else if(name==='notice-ok'){pdf.notice=false;renderPdf();}
  else if(name==='across')chromePopover(node,'Pages across',`<div class="segmented">${[1,2,3,4].map(n=>`<button data-pdf="across-${n}" class="${pdf.across===n?'selected':''}" aria-pressed="${pdf.across===n}">${n}</button>`).join('')}</div>`);
  else if(name.startsWith('across-')){const page=pdf.page;pdf.across=+name.slice(7);closeChromePopover();renderPdf();scrollToPage(page);}
}
function initPdf(){
  [['pdf-across','across'],['pdf-contents','contents'],['pdf-find','find']].forEach(([id,glyph])=>$('#'+id).innerHTML=icon(glyph));
  renderLibrary();
  document.addEventListener('click',event=>{
    const control=event.target.closest('[data-pdf]');
    if(control){pdfAction(control.dataset.pdf,control);return;}
    const page=event.target.closest('[data-pdf-page]');
    if(page){scrollToPage(+page.dataset.pdfPage);return;}
    const menu=event.target.closest('[data-action^="pdf-"]')?.dataset.action;
    if(menu==='pdf-copy'){closeMenu();toast('Copied');}
    if(menu==='pdf-find-selection'){closeMenu();pdf.find='Revenue';pdf.select=false;renderPdf();showHit();}
  });
  // The PDF editor is not drawn yet: Edit stays where it will be, and says so.
  $('#enter-editor').addEventListener('click',event=>{if(currentMedia().pdf){event.stopImmediatePropagation();toast('The PDF editor comes in the next pass of the prototype.');}},true);
  $('#pdf-across').addEventListener('click',event=>{event.stopPropagation();pdfAction('across',event.currentTarget);});
  $('#pdf-contents').addEventListener('click',()=>pdfAction('contents'));
  document.addEventListener('submit',event=>{
    if(!event.target.matches('[data-pdf-form]'))return;
    event.preventDefault();
    const typed=event.target.querySelector('input').value;
    if(typed==='coast'){pdf.locked=false;pdf.wrong=false;}else pdf.wrong=true;
    renderPdf();
  });
  document.addEventListener('input',event=>{if(event.target.id==='pdf-find-input'){pdf.find=event.target.value;pdf.findAt=0;$('#pdf-view').dataset.key='';renderPdf();event.target.focus();showHit();}});
  document.addEventListener('keydown',event=>{
    if(!pdfShown()||$('#dialog').open)return;
    const ctrl=event.ctrlKey||event.metaKey;
    if(ctrl&&event.key.toLowerCase()==='f'&&!pdf.locked){event.preventDefault();pdfAction('find');}
    else if(event.key==='Escape'&&pdf.find!==null){event.preventDefault();event.stopImmediatePropagation();pdfAction('find-done');}
    else if(event.key==='Enter'&&event.target.id==='pdf-find-input'){event.preventDefault();pdfAction(event.shiftKey?'find-previous':'find-next');}
  },true);
  $('#pdf-view').addEventListener('scroll',onPdfScroll,{passive:true});
  new ResizeObserver(()=>{if(pdfShown())layoutPdf();}).observe($('#stage'));
}
initPdf();
