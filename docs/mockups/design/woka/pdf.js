/* PDF in the viewer (R111-002, first pass): a PDF is a multi-page still. The pages scroll vertically,
   1–4 across; the frame strip is the page strip; ←/→ and the carousel still go to the next file.
   Contents, find, selection, the password prompt and the owner-restriction notice are drawn here.
   The pages are HTML, so the text can be found and selected as the app's text layer will be. */
Object.assign(icons,{
  lock:'<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  contents:'<path d="M9 6h11M9 12h11M9 18h11"/><circle cx="4.5" cy="6" r=".6"/><circle cx="4.5" cy="12" r=".6"/><circle cx="4.5" cy="18" r=".6"/>',
  across:'<rect x="3" y="5" width="7.5" height="14" rx="1.5"/><rect x="13.5" y="5" width="7.5" height="14" rx="1.5"/>',
  find:'<circle cx="11" cy="11" r="6"/><path d="m20 20-4.5-4.5"/>',
  up:'<path d="m6 15 6-6 6 6"/>',down:'<path d="m6 9 6 6 6-6"/>',
  shield:'<path d="M12 3 5 6v6c0 4 3 7.5 7 9 4-1.5 7-5 7-9V6Z"/><path d="M12 8v5m0 3v.5"/>',
  file:'<path d="M5 11.5V5a2 2 0 0 1 2-2h7l5 5v3.5l-3.5 2-3.5-2-3.5 2-3.5-2Z"/><path d="M14 3v5h5"/><path transform="rotate(6 12 18) translate(0.6 0.4)" d="M5 15l3.5 2 3.5-2 3.5 2 3.5-2v4a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2Z"/>'
});
const PDF_FOLDER='Documents';
const REPORT_OUTLINE=[
  [0,'A letter from the founders',3],[0,'The year in numbers',4],[1,'Revenue',5],[1,'Costs',7],[1,'Cash',8],
  [0,'Our studios',10],[1,'Lisbon',11],[1,'Reykjavík',12],[0,'People',14],[0,'Sustainability',16],
  [0,'Financial statements',18],[1,'Income statement',19],[1,'Balance sheet',21],[0,'Outlook for 2026',23]
];
const PDF_TEXT=[
  'Revenue grew by 18 % to 4.2 million euros, with two thirds of it from repeat clients. The studio in Lisbon passed Reykjavík in revenue for the first time, while Reykjavík kept the higher gross margin.',
  'We hired eleven people and lost two. Nine of the new colleagues work in production; the rest joined finance and the client desk, which until March was one person answering every call herself.',
  'Costs rose more slowly than revenue. Rent stayed flat after we renegotiated the Lisbon lease, and the move to shared render nodes cut the electricity bill by a fifth compared with last year.',
  'Cash at the end of the year was 1.1 million euros, enough for nine months of operations without new work. We repaid the second half of the equipment loan in October, a year early.',
  'Every studio now reports its numbers on the same template, monthly, so the figures in this report come from one ledger rather than three spreadsheets reconciled by hand in January.',
  'Clients asked for shorter projects and faster drafts. We answered with a two-week format that now makes up a quarter of all bookings and, measured per day, earns more than the long projects.',
  'Next year we plan modest growth: revenue of 4.6 million euros, no new studio, and a second production team in Lisbon. The risks are the exchange rate for our Icelandic clients and two large renewals.'
];
const LEASE_TEXT=[
  'The landlord lets to the tenant the second floor of the building at Rua das Flores 28, Lisbon, with the storage room in the basement, for use as a studio and office.',
  'The lease runs for five years from 1 April 2025. Either party may end it with six months’ written notice, given no earlier than the end of the second year.',
  'The monthly rent is 3,400 euros, paid by the eighth day of each month. It is adjusted each April by the consumer price index published for the previous year.',
  'The tenant keeps the premises in good order and repairs damage it causes. Structural repairs, the roof and the shared stairwell remain the landlord’s.',
  'The tenant may not sublet the premises or assign this lease without the landlord’s written consent, which is not to be withheld without reason.'
];
const TAX_TEXT=[
  'Part B. Income from employment under contracts of employment, and from contracts of mandate and specific work, as stated by the payer on form PIT-11.',
  'Part C. Deductions from income: contributions paid to the pension and disability insurance, and the deduction for internet use, up to the annual limit.',
  'Part D. Tax due is calculated on income after deductions, by the scale, with the tax-free amount applied once for the year.'
];
const PDF_DOCS={
  report:{pages:24,outline:REPORT_OUTLINE,cover:'Annual report 2025',by:'Coastline Studio',photo:true},
  lease:{pages:9,cover:'Lease agreement',by:'Rua das Flores 28, Lisbon',restricted:'printing, copying text and changes',text:LEASE_TEXT},
  tax:{pages:6,cover:'Tax return 2025',by:'Form PIT-37',password:true,text:TAX_TEXT},
  // R111-119: a file the engine cannot draw — a page glyph in the tile's place, no page count.
  scan:{pages:0,broken:true}
};
libraryMedia.push(
  {id:'report',name:'Annual report 2025.pdf',view:'0 0 595 842',pdf:'report',folder:PDF_FOLDER,size:'2.4 MB'},
  {id:'lease',name:'Lease agreement.pdf',view:'0 0 595 842.1',pdf:'lease',folder:PDF_FOLDER,size:'640 KB'},
  {id:'tax',name:'Tax return 2025.pdf',view:'0 0 595 842.2',pdf:'tax',folder:PDF_FOLDER,size:'310 KB'},
  {id:'scan',name:'Scan 2019.pdf',view:'0 0 595 842.3',pdf:'scan',folder:PDF_FOLDER,size:'1.1 MB'}
);
FOLDERS[PDF_FOLDER]={media:()=>libraryMedia.filter(item=>item.folder===PDF_FOLDER)};
ROOTS.unshift(PDF_FOLDER);
const pdfByView=view=>libraryMedia.find(item=>item.pdf&&item.view===view);
const pdfDefaults=doc=>({doc,across:1,contents:false,find:null,findAt:0,select:false,locked:!!PDF_DOCS[doc].password,wrong:false,notice:!!PDF_DOCS[doc].restricted,page:1,scene:doc});
let pdf=pdfDefaults('report');
const pdfShown=()=>!!currentMedia().pdf&&!PDF_DOCS[currentMedia().pdf].broken&&viewerMode&&!libraryShown();

/* What a page says: the cover, the contents, a chapter opening, a figures page, or running text. */
function pageTitle(doc,number){
  const outline=PDF_DOCS[doc].outline||[];
  const here=[...outline].reverse().find(([,,page])=>page<=number);
  return here?here[1]:PDF_DOCS[doc].cover;
}
// Page 5 opens with the revenue paragraph, which the selection scene selects.
function paragraphs(number,count,doc='report'){const pool=PDF_DOCS[doc].text??PDF_TEXT,first=number===5?0:number*3;return Array.from({length:count},(_,i)=>pool[(first+i)%pool.length]);}
function pageBody(doc,number){
  const info=PDF_DOCS[doc];
  if(number===1)return `${info.photo?`<div class="pdf-cover-photo">${photoSvg('560 120 640 420')}</div>`:'<div class="pdf-cover-space"></div>'}<h1>${info.cover}</h1><p class="pdf-by">${info.by}</p><div class="pdf-cover-text">${paragraphs(1,info.photo?2:6,doc).map(text=>`<p>${text}</p>`).join('')}</div>`;
  if(doc==='report'&&number===2)return `<h2>Contents</h2><ol class="pdf-toc">${REPORT_OUTLINE.map(([level,title,page])=>`<li class="level-${level}"><span>${title}</span><i></i><span>${page}</span></li>`).join('')}</ol>`;
  const outline=info.outline||[],opening=outline.find(([level,,page])=>page===number&&level===0);
  const heading=opening?`<h2>${opening[1]}</h2>`:`<p class="pdf-running">${pageTitle(doc,number)}</p>`;
  const chart=doc==='report'&&number===4?`<figure class="pdf-chart"><svg viewBox="0 0 300 120" aria-hidden="true">${[38,52,61,70].map((h,i)=>`<rect x="${20+i*70}" y="${110-h*1.4}" width="40" height="${h*1.4}" rx="3"/>`).join('')}</svg><figcaption>Revenue by quarter, million euros</figcaption></figure>`:'';
  return heading+chart+paragraphs(number,chart?6:opening?9:10,doc).map(text=>`<p>${text}</p>`).join('');
}
function pageHtml(doc,number){
  return `<article class="pdf-page" data-page="${number}" aria-label="Page ${number}"><div class="pdf-sheet">${pageBody(doc,number)}<span class="pdf-folio">${number}</span></div></article>`;
}
/* A page as a picture, for the page strip, the carousel and the library tile: the top of the page. */
function pageSvg(doc,number){
  const info=PDF_DOCS[doc];
  if(info.password||info.broken)return `<svg viewBox="0 0 595 842" preserveAspectRatio="xMidYMin slice" class="pdf-thumb locked" aria-hidden="true"><rect width="595" height="842"/><g class="glyph" transform="translate(250 340) scale(4)">${info.broken?icons.file:icons.lock}</g></svg>`;
  const cover=number===1&&info.photo,lines=Array.from({length:cover?6:number===1?14:18},(_,i)=>`<rect class="ink" x="60" y="${(cover?540:number===1?300:150)+i*34}" width="${i%5===4?300:475}" height="9" rx="4"/>`).join('');
  const top=cover?`<svg x="0" y="0" width="595" height="380" viewBox="560 120 640 420" preserveAspectRatio="xMidYMid slice"><image href="../../assets/screenshots/photo-viewer.png" width="1440" height="900"/></svg><rect class="title" x="60" y="440" width="380" height="30" rx="6"/>`:number===1?`<rect class="title" x="60" y="200" width="400" height="34" rx="6"/>`:`<rect class="title" x="60" y="80" width="260" height="22" rx="6"/>`;
  return `<svg viewBox="0 0 595 842" preserveAspectRatio="xMidYMin slice" class="pdf-thumb" aria-hidden="true"><rect class="paper" width="595" height="842"/>${top}${lines}</svg>`;
}
const basePhotoSvg=photoSvg;
photoSvg=function(view){const item=pdfByView(view);return item?pageSvg(item.pdf,1):basePhotoSvg(view);};
const baseTileChip=tileChip;
tileChip=function(item){return item.pdf?`<span class="lib-chip">${item.pdf==='tax'?icon('lock'):''}<span>PDF</span></span>`:baseTileChip(item);};
const baseCarouselBadge=carouselBadge;
carouselBadge=function(item){return item.pdf?`<span class="media-chip">${item.pdf==='tax'?icon('lock'):''}<span>PDF</span></span>`:baseCarouselBadge(item);};
const baseMediaMeta=mediaMeta;
mediaMeta=function(item){
  if(!item.pdf)return baseMediaMeta(item);
  const info=PDF_DOCS[item.pdf];
  if(info.broken)return `PDF · ${item.size}`;
  return info.password?`PDF · locked · ${item.size}`:`PDF · ${info.pages} pages · ${item.size}`;
};
