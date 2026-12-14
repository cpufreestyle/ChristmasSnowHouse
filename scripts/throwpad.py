"""PICO emulator throw pad. Each drag becomes one complete tracked hand sequence."""
from pathlib import Path
import os,sys,time,threading,queue,json,math,tkinter as tk
sys.path.insert(0,os.environ.get('PICO_TEST_CLIENT',r'D:\pico-tools\emulator\skills\emulator-test-server-client'))
import client
api=client.Client()
log=Path(__file__).with_name('gestures.log')
def gesture(side,dx,dy,ms=700):
    # Calibrated for 80 degrees, right-eye projection in PICO Emulator 6.3.
    tracks=[]
    for hand in (['left','right'] if side=='both' else [side]):
        k=[]
        x=.365 if hand=='left' else .704
        def add(at,X,Y,Z,g):
            k.append(dict(atMs=at,x=max(.02,min(.98,X)),y=max(.02,min(.98,Y)),depthMeters=Z,gesture=g))
        add(0,x,.78,.48,'open')
        add(130,x,.658,.515,'open')
        add(240,x,.658,.515,'pinch')
        add(415,x,.658,.515,'pinch')
        d=max(200,min(ms,1000))
        X=x+dx*.29
        Y=.658-dy*.255
        z=.515+.1*max(dy,0)
        add(415+d,X,Y,z,'pinch')
        add(555+d,X,Y,z,'open')
        add(765+d,x,.89,.42,'release')
        tracks.append(dict(hand=hand,keyframes=k))
    if side=='pull':
        tracks=json.loads((Path(__file__).parent/'gestures'/'pull.json').read_text(encoding='utf-8-sig'))
    s=api.get_state()
    v=s['data']
    cap=v['capabilities']['spatial_hand_input_v1']
    if not (s['protocolVersion']==1 and cap['supported'] and cap['version']==1 and v['uiControlEnabled'] and v['interaction']['mode']=='eye_hand'):
        raise RuntimeError('请切换到眼手模式并启用模拟器测试服务')
    if v['handInput']['active'] or v['gazeInput']['active'] or v['inputAction']['active']:
        raise RuntimeError('手势通道正在使用，请稍后重试')
    result=api.hand_sequence(tracks,wait=True)
    done=api.get_state()['data']['handInput']['sequenceAction']
    with log.open('a',encoding='utf8') as f:
        print(json.dumps([s['requestId'],result['requestId'],done,tracks]),file=f)
    if done['state']!='completed': raise RuntimeError(str(done))
    return done['actionId']
if __name__=='__main__' and '--test' in sys.argv:
    print(gesture('right',-.21,.94))
    time.sleep(1.25)
    print(gesture('both',0,.9))
    sys.exit()
def window():
    w=tk.Tk()
    w.title('拆礼物与投星  /  模拟器投星板')
    w.geometry('346x400+16+135')
    w.deiconify()
    w.state('normal')
    w.resizable(False,False)
    w.configure(bg='#081830')
    c=tk.Canvas(w,width=346,height=400,bg='#081830',highlightthickness=0)
    c.pack()
    def word(x,y,s,n=11,col='#ffdf9c'):
        return c.create_text(x,y,text=s,fill=col,font=('Microsoft YaHei UI',n,'bold'))
    c.create_rectangle(18,10,328,56,fill='#643231',outline='#ffd78a')
    word(173,33,'①  光环亮满后，点此拉开礼盒',12)
    word(173,83,'②  按住下方星星，向上划，松开投喂',10,'#e2ecff')
    for i in range(3):
        x=66+107*i
        col=['#73f5e6','#ffe0a0','#ffc377'][i]
        c.create_line(x,232,x,118,width=2,fill='#50657f',arrow='last')
        word(x,266,'★',38,col)
        word(x,314,['左手','双手','右手'][i],12,col)
    msg=word(173,363,'拖得越高，抛得越远',10,'#d6eaff')
    results=queue.Queue()
    drag=None
    busy=False
    def press(e):
        nonlocal drag
        if '--gui-test' in sys.argv:print(e.x,e.y)
        if not busy and 10<=e.y<=56:
            drag=(e.x,e.y,time.monotonic(),'pull')
            return
        if busy or not 223<=e.y<=322:return
        drag=(e.x,e.y,time.monotonic(),['left','both','right'][min(2,max(0,int((e.x-12)/107)))])
    def move(e):
        if not drag:return
        c.delete('line')
        c.create_line(*drag[:2],e.x,e.y,fill='#fff1be',width=4,arrow='last',tags='line')
    def send(e):
        nonlocal busy,drag
        if not drag:return
        x,y,start,hand=drag
        drag=None
        busy=True
        c.itemconfig(msg,text='正在发送手势…')
        def play():
            try:
                action=gesture(hand,(e.x-x)/155,(y-e.y)/160,int((time.monotonic()-start)*1000))
                results.put('手势已发送  ·  '+str(action))
            except Exception as exc:
                print(repr(exc),file=sys.stderr)
                results.put(str(exc)[:24])
        threading.Thread(target=play,daemon=True).start()
    def poll():
        nonlocal busy
        if not results.empty():
            busy=False
            c.delete('line')
            c.itemconfig(msg,text=results.get())
        w.after(70,poll)
    w.bind('<Button-1>',press)
    w.bind('<B1-Motion>',move)
    w.bind('<ButtonRelease-1>',send)
    poll()
    if '--gui-test' in sys.argv:
        w.after(280,lambda:print('window',w.state(),c.winfo_ismapped()))
        w.after(400,lambda:c.event_generate('<ButtonPress-1>',x=173,y=266,when='tail'))
        w.after(610,lambda:c.event_generate('<B1-Motion>',x=159,y=162))
        w.after(995,lambda:c.event_generate('<ButtonRelease-1>',x=147,y=112))
        w.after(5800,w.destroy)
    w.mainloop()
if __name__=='__main__':window()
