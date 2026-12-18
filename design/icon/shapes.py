import math
def pt(r,a): return (54+r*math.cos(math.radians(a)),54+r*math.sin(math.radians(a)))
def sectors(cols,ro,ri,gap,rc=3):
    s=''
    for i,c in enumerate(cols):
        a0,a1=-90+i*90,-90+(i+1)*90
        d=lambda r: math.degrees((gap/2+rc)/r)
        ro2,ri2=ro-rc,ri+rc
        p1=pt(ro2,a0+d(ro2)); p2=pt(ro2,a1-d(ro2)); p3=pt(ri2,a1-d(ri2)); p4=pt(ri2,a0+d(ri2))
        s+=f'<path d="M{p1[0]:.2f},{p1[1]:.2f} A{ro2},{ro2} 0 0 1 {p2[0]:.2f},{p2[1]:.2f} L{p3[0]:.2f},{p3[1]:.2f} A{ri2},{ri2} 0 0 0 {p4[0]:.2f},{p4[1]:.2f} Z" fill="{c}" stroke="{c}" stroke-width="{2*rc}" stroke-linejoin="round"/>'
    return s
ring=lambda r,c,w=1.6: f'<circle cx="54" cy="54" r="{r}" fill="none" stroke="{c}" stroke-width="{w}"/>'
dot=lambda r,c: f'<circle cx="54" cy="54" r="{r}" fill="{c}"/>'
# три сохранённых варианта; cols — сегменты по часовой от верхнего правого, line — тонкие линии
SHAPES = {
  'кольцо-2': lambda cols, line: sectors(cols,28,13,5),
  'кольцо-3': lambda cols, line: sectors(cols,30,11,5),
  'мишень-1': lambda cols, line: sectors(cols,28,14,5)+ring(9,line)+dot(4.5,line),
}
def svg(bg, fg, size=432): return f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 108 108"><rect width="108" height="108" fill="{bg}"/>{fg}</svg>\n'
