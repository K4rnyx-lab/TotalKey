// SPDX-FileCopyrightText: 2026 KnX
// SPDX-License-Identifier: GPL-3.0-or-later
// Parte de TotalAtril, creado por KnX & Claude (Anthropic): https://github.com/K4rnyx-lab/TotalAtril (condiciones de procedencia en AVISO.txt)

// Listas de pruebas en Word, con un recuadro para responder en cada punto.
// Uso: NODE_PATH=$(npm root -g) node lista.js prueba-16.json salida.docx
const {Document,Packer,Paragraph,TextRun,Table,TableRow,TableCell,WidthType,ShadingType,BorderStyle,HeadingLevel,Footer,PageNumber,LevelFormat,VerticalAlign}=require('docx');
const fs=require('fs'),d=JSON.parse(fs.readFileSync(process.argv[2]));
const F='Arial',AZ='0057B8',W=9866,COL=[850,5016,4000];
// Para repetir solo algunas con su número de siempre: `num` en el bloque o el número como tercer dato de la prueba.
// **negrita** dentro del texto
const tr=(s,o={})=>s.split('**').map((t,i)=>new TextRun({text:t,font:F,size:24,...o,bold:o.bold||i%2==1})).filter((_,i,a)=>true);
const p=(s,o={},r={})=>new Paragraph({spacing:{before:0,after:100},...o,children:tr(s,r)});
const cel=(w,k,sh,o={})=>new TableCell({...o,width:{size:w,type:WidthType.DXA},verticalAlign:VerticalAlign.CENTER,shading:sh?{type:ShadingType.CLEAR,fill:sh}:undefined,margins:{top:90,bottom:90,left:110,right:110},children:k});
// Donde escribe el usuario: la etiqueta y, detrás, letra normal.
const resp=(w,o)=>cel(w,[new Paragraph({spacing:{before:40,after:40},run:{font:F,size:24,color:'000000'},children:[]})],'FFF8D6',o);
const b={style:BorderStyle.SINGLE,size:4,color:'B8C4D6'},bs={top:b,bottom:b,left:b,right:b,insideHorizontal:b,insideVertical:b};
const cu=[p(d.titulo,{heading:HeadingLevel.TITLE},{size:40,bold:true,color:AZ}),p(d.sub,{spacing:{before:0,after:200}},{color:'555555'})];
for(const x of d.intro) cu.push(new Paragraph({numbering:{reference:'pt',level:0},spacing:{before:0,after:80},children:tr(x)}));
d.bloques.forEach((q,i)=>{
  cu.push(new Paragraph({heading:HeadingLevel.HEADING_1,pageBreakBefore:false,children:[new TextRun({text:`Bloque ${q.num??i+1}: ${q.titulo}`})]}));
  if(q.nota) cu.push(p(q.nota,{keepNext:true,spacing:{before:0,after:140}}));
  cu.push(new Table({width:{size:W,type:WidthType.DXA},columnWidths:COL,borders:bs,rows:[
    new TableRow({tableHeader:true,cantSplit:true,children:['N.º','Qué hacer','Qué debe pasar'].map((t,k)=>cel(COL[k],[p(t,{spacing:{before:0,after:0},keepNext:true},{bold:true,color:'FFFFFF'})],AZ))}),
    ...q.pruebas.flatMap(([a,c,num],n)=>[new TableRow({cantSplit:true,children:[
      cel(COL[0],[p(num??`${q.num??i+1}.${n+1}`,{spacing:{before:0,after:0},keepNext:true},{bold:true,color:AZ})],'EAF1FB',{rowSpan:2}),
      cel(COL[1],a.split('\n').map(l=>p(l,{spacing:{before:0,after:0},keepNext:true}))),cel(COL[2],[p(c,{spacing:{before:0,after:0},keepNext:true})])]}),
      new TableRow({cantSplit:true,children:[resp(COL[1]+COL[2],{columnSpan:2})]})])]}));
});
if(d.final){cu.push(new Paragraph({heading:HeadingLevel.HEADING_1,children:[new TextRun('Para decirme cuando acabes')]}));cu.push(new Table({width:{size:W,type:WidthType.DXA},columnWidths:[W],borders:bs,rows:d.final.flatMap(x=>[new TableRow({cantSplit:true,children:[cel(W,[p(x,{spacing:{before:0,after:0},keepNext:true})])]}),new TableRow({cantSplit:true,children:[resp(W,{})]})])}));}
const h=(s,be,af)=>({run:{font:F,size:s,bold:true,color:AZ},paragraph:{spacing:{before:be,after:af},keepNext:true}});
const doc=new Document({creator:'TotalAtril',title:d.titulo,styles:{default:{document:{run:{font:F,size:24,language:{value:'es-ES'}}},title:h(40,0,80),heading1:h(30,360,140)}},
 numbering:{config:[{reference:'pt',levels:[{level:0,format:LevelFormat.BULLET,text:'•',style:{paragraph:{indent:{left:400,hanging:260}}}}]}]},
 sections:[{properties:{page:{size:{width:11906,height:16838},margin:{top:1000,bottom:1000,left:1020,right:1020}}},footers:{default:new Footer({children:[new Paragraph({alignment:'center',children:[new TextRun({font:F,size:18,color:'777777',children:[d.titulo+' · página ',PageNumber.CURRENT]})]})]})},children:cu}]});
Packer.toBuffer(doc).then(x=>fs.writeFileSync(process.argv[3],x));
