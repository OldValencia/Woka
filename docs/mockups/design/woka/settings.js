/* Settings keeps its categories on the left. Viewer opening preferences also drive the preview. */
const openingPictures=['pick','Pictures',['Fit','Fill'],'Fit'];
const openingVideos=['pick','Videos',['Fit','Fill'],'Fit'];
const enlargePictures=['toggle','Enlarge small pictures','Scale pictures up when they are smaller than the viewer.',false];
const resumeMode=['pick','Resume playback',['Off','Long videos','Always'],'Long videos'];
const resumeThreshold=['stepper','Resume videos longer than',20];
const watchedWhen=['pick','Mark as watched',['Most of it','The very end'],'Most of it'];
const dimWatched=['toggle','Dim watched thumbnails','Dim videos you have already started.',false];
const toolRows=tools=>tools.map(([title,description])=>['toggle',title,description,true]);
function openingSizeOf(item){
  return item.video?{preset:openingVideos[3],enlarge:true}:{preset:openingPictures[3],enlarge:enlargePictures[3]};
}

const SETTINGS=[
  {name:'Appearance',icon:'image',sections:[['Theme',[['pick','Colour scheme',['System','Light','Dark'],'Dark']]]]},
  {name:'Library',icon:'folder',sections:[['File grid',[['toggle','Show file names','Display names under thumbnails.',true],['toggle','Show hidden files','Include files and folders hidden by Windows.',false]]]]},
  {name:'Viewer',icon:'carousel',sections:[
    ['Opening size',[openingPictures,openingVideos,enlargePictures]],
    ['Navigation',[['pick','Filmstrip',['Auto Hide','Always On','Hidden'],'Always On']]],
    ['Fullscreen & picture-in-picture',[
      ['toggle','Ambient fill in fullscreen','Fill the black bars around a video with colour from the picture.',false],
      ['toggle','Keep picture-in-picture on top','Keep the floating window above other apps.',true]]]
  ]},
  {name:'Playback',icon:'play',sections:[
    ['Player controls',[
      ['pick','Time display',['Total','Remaining'],'Total'],
      ['toggle','System media controls','Use media keys and the system Now Playing panel.',true]]],
    ['Viewing progress',[resumeMode,resumeThreshold,watchedWhen,dimWatched]],
    ['Audio & subtitles',[
      ['toggle','Remember tracks per folder','Reuse audio and subtitle choices when opening another file in that folder.',true]]],
    ['Saved playback data',[
      ['danger','Clear watch history','Clear history','Reset watched marks and saved positions.'],
      ['danger','Clear saved track choices','Clear choices','Restore the default audio and subtitle selections.']
    ],{collapsed:true}]
  ]},
  {name:'Editor',icon:'markup',
    hint:'Turning off a tool hides it and stops applying edits previously made with it.',
    sections:[
      ['Framing & size',toolRows([
        ['Transform','Rotate and flip'],
        ['Crop','Choose the region to keep'],
        ['Resize','Set the output dimensions']
      ])],
      ['Colour & markup',toolRows([
        ['Adjust','Exposure, colour and contrast'],
        ['Styles','Undertones, looks and a tone pad'],
        ['HDR','Control high dynamic range'],
        ['Markup','Arrows, boxes, freehand and text']
      ])],
      ['Timeline & cover',toolRows([
        ['Clips','Cut, order, speed and freeze'],
        ['Audio','Mute, volume and fades'],
        ['Cover','Choose the frame shown in the grid']
      ])]
    ]},
  {name:'OS Integration',icon:'settings',sections:[['Windows Explorer',[['action','Default Media App','Associate supported media formats with Woka.','Associate Formats'],['toggle','Explorer Context Menu','Show "Open with Woka" on folders in Windows Explorer',true]]]]},
  {name:'About',icon:'info',about:true}
];
let settingsPanel='Viewer';
function settingsRow(row,key){
  const [type]=row;
  if(type==='pick')return `<div class="set-row"><span class="set-text"><b>${row[1]}</b></span><div class="set-seg" role="group" aria-label="${row[1]}" data-set="${key}">${row[2].map(option=>`<button aria-pressed="${option===row[3]}" data-option="${option}">${option}</button>`).join('')}</div></div>`;
  if(type==='hint')return `<p class="set-hint">${row[1]}</p>`;
  if(type==='toggle')return `<label class="set-row"><span class="set-text"><b>${row[1]}</b><span>${row[2]}</span></span><input type="checkbox" class="set-switch" data-set="${key}" ${row[3]?'checked':''}></label>`;
  if(type==='stepper')return `<div class="set-row"><span class="set-text"><b>${row[1]}</b></span><div class="set-stepper" role="group" aria-label="${row[1]}" data-set="${key}"><button data-delta="-5" aria-label="Shorter">−</button><b>${row[2]} min</b><button data-delta="5" aria-label="Longer">+</button></div></div>`;
  if(type==='action')return `<div class="set-row"><span class="set-text"><b>${row[1]}</b><span>${row[2]}</span></span><button class="set-action" data-set-action>${row[3]}</button></div>`;
  return `<div class="set-danger" data-set-danger><p class="set-hint" hidden>${row[3]}</p><button class="set-danger-button" data-step="ask">${row[1]}</button><span class="set-confirm" hidden><button class="set-confirm-button" data-step="confirm">${row[2]}</button><button class="set-cancel" data-step="cancel">Cancel</button></span></div>`;
}
function settingsPanelHtml(panel){
  if(panel.about)return `<div class="set-about"><div class="set-logo"><img src="../../assets/brand/woka-logo.svg" alt="Woka"><span>v1.0.9</span></div><p>A minimalist viewer and editor for the media already on your disk.</p><h3>Project &amp; community</h3><div class="set-row set-link"><span class="set-text"><b>GitHub Repository</b><span>Source code, release notes and issue tracker</span></span>${icon('chevronRight')}</div><h3>Support development</h3><p class="set-hint">Woka is free. If it saves you time, you can help keep it going.</p><div class="set-support"><button>GitHub Sponsors</button><button>Ko-fi</button><button>Buy Me a Coffee</button></div><h3>Credits</h3><p class="set-credits">Icons: Phosphor (MIT). Video: FFmpeg (LGPL) through JavaCV.</p></div>`;
  const sections=panel.sections.map(([label,rows,options],index)=>{
    const content=rows.map((row,at)=>{
      const markup=settingsRow(row,`${panel.name}:${index}:${at}`);
      if(row===resumeThreshold)return `<div data-resume="long">${markup}</div>`;
      if(row===watchedWhen||row===dimWatched)return `<div data-resume="on">${markup}</div>`;
      return markup;
    }).join('');
    if(options?.collapsed)return `<details class="set-details"><summary>${label}</summary><div class="set-details-content">${content}</div></details>`;
    return `<section class="set-section"><h3>${label}</h3>${content}</section>`;
  }).join('');
  return panel.hint?`<p class="set-panel-hint">${panel.hint}</p>${sections}`:sections;
}
function renderSettings(){
  const panel=SETTINGS.find(each=>each.name===settingsPanel);
  $('#settings-overlay').innerHTML=`<div class="set-card" role="dialog" aria-modal="true" aria-label="Settings"><div class="set-head"><h2>Settings</h2><button class="set-close" data-set-close aria-label="Close">${icon('close')}</button></div><div class="set-body"><nav class="set-categories" aria-label="Settings categories">${SETTINGS.map(each=>`<button aria-current="${each.name===settingsPanel}" data-set-panel="${each.name}">${icon(each.icon)}<span>${each.name}</span></button>`).join('')}</nav><div class="set-panel"><h3 class="set-panel-title">${panel.name}</h3>${settingsPanelHtml(panel)}</div></div></div>`;
  syncResumeSettings();
}
function openSettings(){renderSettings();$('#settings-overlay').hidden=false;$('.set-categories [aria-current="true"]').focus();}
function closeSettings(){$('#settings-overlay').hidden=true;}
function settingFor(control){
  const [name,section,row]=control.dataset.set.split(':');
  return SETTINGS.find(each=>each.name===name).sections[section][1][row];
}
function syncResumeSettings(){
  for(const row of document.querySelectorAll('.set-panel [data-resume]')){
    row.hidden=row.dataset.resume==='long'?resumeMode[3]!=='Long videos':resumeMode[3]==='Off';
  }
}
function initSettings(){
  const overlay=$('#settings-overlay');
  overlay.addEventListener('click',event=>{
    const t=event.target;
    if(t===overlay||t.closest('[data-set-close]')){closeSettings();return;}
    const panel=t.closest('[data-set-panel]');if(panel){settingsPanel=panel.dataset.setPanel;renderSettings();$('.set-categories [aria-current="true"]').focus();return;}
    const option=t.closest('[data-option]');
    if(option){
      const group=option.parentElement;
      const row=settingFor(group);
      row[3]=option.dataset.option;
      group.querySelectorAll('button').forEach(button=>button.setAttribute('aria-pressed',button===option));
      if(row===resumeMode)syncResumeSettings();
      return;
    }
    const delta=t.closest('[data-delta]');
    if(delta){
      const stepper=delta.parentElement,row=settingFor(stepper);
      row[2]=clamp(row[2]+Number(delta.dataset.delta),5,240);
      stepper.querySelector('b').textContent=`${row[2]} min`;
      return;
    }
    const step=t.closest('[data-step]');
    if(step){const box=step.closest('[data-set-danger]'),asking=step.dataset.step==='ask';
      box.querySelector('.set-hint').hidden=!asking||!box.querySelector('.set-hint').textContent;box.querySelector('.set-danger-button').hidden=asking;box.querySelector('.set-confirm').hidden=!asking;
      if(step.dataset.step==='confirm')toast('Done.');}
  });
  overlay.addEventListener('change',event=>{
    if(event.target.matches('input[data-set]'))settingFor(event.target)[3]=event.target.checked;
  });
  document.addEventListener('keydown',event=>{if(event.key==='Escape'&&!overlay.hidden){event.stopImmediatePropagation();closeSettings();}},true);
}
