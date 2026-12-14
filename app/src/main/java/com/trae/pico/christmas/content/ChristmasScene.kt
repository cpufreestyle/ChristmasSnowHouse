package com.trae.pico.christmas.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.tracking.hand.*
import com.pico.spatial.tracking.hmd.*
import kotlinx.coroutines.yield
import kotlin.math.*

private const val TAG = "Northlight"
private const val ROUND = 45f
private const val TAU = 6.2831853f
private fun ease(x:Float):Float {
    val t=x.coerceIn(0f,1f)
    return t*t*(3-2*t)
}
private fun Entity.pose(p:Vector3, scale:Float=1f, yaw:Float=0f, tilt:Float=0f) {
    components[TransformComponent::class.java]?.apply {
        setPosition(p)
        setScaleVector(Vector3(scale,scale,scale))
        setEulerAngles(EulerAngles(0f,yaw,tilt))
    }
}
private fun Entity.hide() = pose(Vector3(0f,-10f,0f),.001f)
private val fingertips=intArrayOf(5,10,15,20,25)
private class Catcher(val star:Entity,val tips:List<Entity>,val halos:List<Entity>,
                      val trail:List<Entity>,val sparks:List<Entity>) {
    private val samples=Array(trail.size){Vector3.ZERO}
    private var sampled=-1f
    fun clearHand(){
        tips.forEach { it.hide() }
        halos.forEach { it.hide() }
        trail.forEach { it.hide() }
        sampled=-1f
    }
    fun lightHand(pose:HandPose?,t:Float,yaw:Float){
        val joints=pose?.handJoints
        val index=joints?.getOrNull(10)?.position
        if(index==null){clearHand();return}
        tips.forEachIndexed { i,tip ->
            val p=joints.getOrNull(fingertips[i])?.position
            if(p==null){
                tip.hide()
                halos.getOrNull(i)?.hide()
            }else{
                tip.pose(p,if(i<2) .74f else .37f)
                halos.getOrNull(i)?.components?.get(TransformComponent::class.java)?.apply {
                    setPosition(p)
                    val r=if(held) .021f else .014f
                    setScaleVector(Vector3(r,r,r))
                    setEulerAngles(EulerAngles(90f,yaw,0f))
                }
            }
        }
        // Sample by time so the trail length is independent of display refresh rate.
        if(sampled<0 || t-sampled>.15f || Vector3.distance(index,samples[0])>.14f){
            samples.fill(index)
            sampled=t
        }else if(t-sampled>=.032f){
            for(i in samples.lastIndex downTo 1)samples[i]=samples[i-1]
            samples[0]=index
            sampled=t
        }
        trail.forEachIndexed { i,spark ->
            val p=samples[i]
            if(Vector3.distance(p,index)<.007f)spark.hide()
            else spark.pose(p+Vector3.UP*(.002f*sin(13*t+i*2f)),.43f*(1f-i.toFloat()/trail.size))
        }
    }
    var closed=false
    var held=false
    var grab=Vector3.ZERO
    var last=Vector3.ZERO
    var lastSeen=-10f
    var launch=-10f
    var from=Vector3.ZERO
    var aim=Vector3.ZERO
    var good=false
    var dual=false
    var perfect=false
    var flying=false
}
class ChristmasScene(private val context:android.content.Context) {
    private val boxes=mutableListOf<Pair<Entity,Entity>>()
    private lateinit var robot:Entity
    private lateinit var pieces:List<Entity>
    private lateinit var fountain:Entity
    private lateinit var shadow:Entity
    private lateinit var carriageShadow:Entity
    private lateinit var cabinShadow:Entity
    private lateinit var pineShadow:Entity
    private lateinit var keyLight:Entity
    private lateinit var pool:Entity
    private lateinit var lamp:Entity
    private lateinit var forge:Entity
    private var swimController:com.pico.spatial.core.ecs.animation.AnimationPlaybackController?=null
    private var lastCheck=-10f
    private lateinit var train:Entity
    private lateinit var rail:Entity
    private var ready=false
    private val starts=arrayOfNulls<Vector3>(2)
    private val dots=mutableListOf<Entity>()
    private val teach=mutableListOf<Entity>()
    private var focus=-1f
    private var opened=-1f
    private val unlock=FloatArray(6){-1f}
    private fun growth(i:Int,t:Float)=if(unlock[i]<0f)0f else ease((t-unlock[i])/.74f)
    private fun toys(t:Float,home:Vector3,age:Float) {
        val a=baseYaw
        val deg=a*57.29578f
        val base=home+offset(0f,-.716f,-2.14f,a)
        val track=growth(3,t)
        val theta=if(unlock[3]<0f)0f else (t-unlock[3])*1.24f-2.5f
        rail.pose(base,max(.001f,track),deg)
        train.pose(base+offset(.89f*sin(theta)*track,.012f,.89f*cos(theta)*track,a),max(.001f,.228f*track),deg+theta*57.29578f)
        pool.pose(base+Vector3.UP*(-.028f),max(.001f,1.25f*track),deg)
        val spot=base+offset(.89f*sin(theta)*track,-.013f,.89f*cos(theta)*track,a)
        carriageShadow.pose(spot,max(.001f,.29f*track),deg)
        lamp.pose(spot+offset(.204f*track*cos(theta),.011f,-.204f*track*sin(theta),a),max(.001f,.213f*track),deg)
        val ageBot=if(unlock[4]<0f)-1f else t-unlock[4]
        if(ageBot<0f){
            robot.hide();forge.hide();shadow.hide()
        } else {
            val fly=ease(ageBot/1.63f)
            val land=ease((ageBot-5.44f)/1.12f)
            val float=sin(t*4f)
            val dock=base+offset(-.66f,.014f,.25f,a)
            val middle=home+offset(0f,-.325f+.017f*float,-1.48f,a)
            val point=Vector3.lerp(Vector3.lerp(base+offset(.29f,0f,.365f,a),middle,fly),dock,land)
            val size=(.66f-.258f*land)*ease(ageBot/.68f)
            val wobble=sin(t*2f)
            robot.pose(point,max(.001f,size),deg+land*22f+(10f-7f*land)*wobble,land*(1-land)*7f*float)
            shadow.pose(dock-Vector3.UP*.003f,max(.001f,.205f*land),deg)
            forge.pose(point+offset(0f,size*.49f,-.19f,a),max(.001f,size*2.39f*(1-land)),deg,ageBot*73f)
            pieces.forEachIndexed { i,part ->
                val thetaPart=i*2.4f+ageBot*1.9f
                val order=when(i){0->0;1->8;8->1;else->i}
                val phase=(ageBot-1.46f-order*.298f)/.68f
                val free=1-ease(phase)
                val r=(if(i==0).24f else .79f)*free
                val lift=when(i){1->.77f;6,7->.11f;else->.41f}
                val bounce=if(phase in 1f..1.4f).039f*sin((phase-1)*7.854f) else 0f
                val scalePart=1-.28f*free
                part.pose(Vector3(r*cos(thetaPart),r*sin(thetaPart)*.72f+lift*(1-scalePart)+bounce,.32f*free*sin(thetaPart*2)),scalePart,free*(180f+95f*i),free*38f*cos(thetaPart))
            }
        }
        val flare=ease((age-.15f)/.65f)*(1-ease((age-1.03f)/1.24f))
        fountain.pose(home+offset(0f,-.076f-.171f*ease(age/.89f),-.831f,a),max(.001f,flare*.74f),deg+age*22f)
        boxes.forEachIndexed { i,(box,lid) ->
            val hero=i==0
            val up=if(hero)ease((age-.18f)/.85f) else growth(i,t)
            val gone=if(hero)ease((age-1.2f)/.66f) else up
            val p=if(hero) home+offset(0f,-.044f+.012f*sin(t*3)-.31f*up,-.88f+.1f*up,a)
                else base+offset((i-3)*.29f,-.038f+.022f*sin(t*2+i),.32f+.045f*abs(i-3),a)
            val size=max(.001f,(if(hero).275f else .149f)*(1-gone))
            val sway=if(hero) 17f+4f*sin(t*1.3f) else 13f*sin(t*1.3f+i)
            val turn=deg+sway+(if(hero && age in 0f.. .3f)9f*sin(age*65) else 0f)
            box.pose(p,size,turn)
            lid.pose(p+offset(.54f*up,.468f*size+.46f*up+.26f*sin(3.14159f*up),-.09f*up,a),max(.001f,size*(1-ease((up-.53f)/.47f))),turn+180*up,-175f*up)
        }
    }
    private val hands=HandTrackingProvider()
    private val head=HMDTrackingProvider()
    private val roots=mutableListOf<Entity>()
    private val players=mutableListOf<Catcher>()
    private lateinit var snow:Entity
    private lateinit var snowDust:List<Entity>
    private lateinit var sledTrail:List<Entity>
    private lateinit var dial:Entity
    private lateinit var plume:Entity
    private lateinit var nova:Entity
    private val rings=mutableListOf<Entity>()
    private val dust=mutableListOf<Entity>()
    private lateinit var island:Entity
    private lateinit var deer:Entity
    private lateinit var tree:Entity
    private lateinit var house:Entity
    private lateinit var sled:Entity
    private lateinit var board:Entity
    private lateinit var ink:UnlitMaterial
    private var lastText=""
    private var active=false
    private var requested=false
    private var center:Vector3?=null
    private var eye=Vector3.ZERO
    private var yaw=0f
    private var baseYaw=0f
    private var target=Vector3.ZERO
    private var orbiting=false
    private var begin=-1f
    private var score=0
    private var combo=0
    private var best=0
    private var feeds=0
    private var hit=-20f
    private var burst=Vector3.ZERO
    private var text=""
    private var lastLap=-1
    private var ended=false
    private var sound:android.media.MediaPlayer?=null
    private val epoch=java.lang.System.nanoTime()
    private val now get()=(java.lang.System.nanoTime()-epoch)*1e-9f
    private fun track() {
        if(active)return
        val permission="com.picovr.permission.HAND_TRACKING"
        if(context.checkSelfPermission(permission)!=0) {
            if(!requested) {
                requested=true
                val owner=generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
                    .filterIsInstance<android.app.Activity>().firstOrNull()
                Log.i(TAG,"permission owner=$owner")
                owner?.requestPermissions(arrayOf(permission),74)
            }
            return
        }
        Log.i(TAG,"Hand tracking ${hands.start()}")
        active=true
    }
    private fun label(s:String) {
        if(s==lastText)return
        lastText=s
        val b=Bitmap.createBitmap(768,88,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        c.drawColor(0xff091934.toInt())
        val border=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color=0xffd9a764.toInt()
            style=Paint.Style.STROKE
            strokeWidth=2.5f
        }
        c.drawRoundRect(5f,5f,763f,83f,25f,25f,border)
        for(x in listOf(36f,732f)){
            c.save()
            c.rotate(45f,x,44f)
            c.drawRect(x-9,35f,x+9,53f,border)
            c.restore()
        }
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color=0xffffdb86.toInt()
            textAlign=Paint.Align.CENTER
            textSize=42f
            isFakeBoldText=true
            textSize*=min(1f,625f/measureText(s))
        }
        c.drawText(s,384f,44f-(p.ascent()+p.descent())/2,p)
        ink.setBaseColorTexture(TextureResource.create(b))
    }
    suspend fun build(c:SpatialViewContent) {
        head.start()
        track()
        fun attach(e:Entity):Entity {
            e.hide()
            roots.add(e)
            c.addEntity(e)
            return e
        }
        fun mat(r:Float,g:Float,b:Float)=UnlitMaterial.create().apply { setBaseColor(Color4(r,g,b,1f)) }
        keyLight=attach(Entity().apply {
            components.set(DirectionalLightComponent(Color4(1f,.78f,.55f,1f),820f,true))
        })
        val reflections=attach(Entity())
        reflections.pose(Vector3.ZERO)
        TextureResource.load("winter.ktx",LoadType.FROM_ASSETS).use { texture ->
            val source=ImageBasedLightSource.Single(texture)
            reflections.components.set(ImageBasedLightComponent(source,8.5f))
            reflections.components.set(StageEnvironmentLightingComponent(source,4f))
        }
        fun shade(node:Entity,metal:Boolean) {
            if(node.components[ModelComponent::class.java]!=null){
                node.components.set(DynamicShadowComponent(true,true,false))
                if(metal)node.components.set(ImageBasedLightReceiverComponent(reflections))
                else node.components.set(EnvironmentLightingSettingsComponent(.38f))
            }
            node.getChildren().forEach { shade(it,metal) }
        }
        val metals=setOf("star","rail","clockwork")
        val solids=metals+setOf("house","tree","village","sled","deer","train","parcel","bow")
        suspend fun model(name:String):Entity {
            val e=Entity()
            e.addChild(context.assets.open("$name.glb").use { Entity.loadSuspend(it,ModelFormat.GLTF) })
            if(name in solids)shade(e,name in metals)
            yield()
            return e
        }
        ink=mat(1f,1f,1f)
        label("午夜玩具奇境    ✦    正在上发条")
        board=attach(ModelEntity(MeshResource.createBox(Vector3(.86f,.099f,.002f),.0009f),ink))
        val h=head.latestData?.hmdPose
        board.pose(Vector3(0f,h?.position?.y?:1.65f,-1.8f))
        dial=attach(model("orrery"))
        plume=attach(model("river"))
        nova=attach(model("nova"))
        island=Entity()
        val whale=Entity()
        val rig=context.assets.open("leviathan.glb").use { Entity.loadSuspend(it,ModelFormat.GLTF) }
        shade(rig,false)
        whale.addChild(rig)
        whale.pose(Vector3(0f,-.372f,0f),.51f)
        island.addChild(whale)
        snow=model("village")
        island.addChild(snow)
        cabinShadow=model("contact")
        pineShadow=model("contact")
        island.addChild(cabinShadow)
        island.addChild(pineShadow)
        tree=model("tree")
        house=model("house")
        deer=model("deer")
        listOf(tree,house,deer).forEach { island.addChild(it) }
        attach(island)
        sled=attach(model("sled"))
        repeat(6){ boxes.add(attach(model("parcel")) to attach(model("bow"))) }
        rail=attach(model("rail"))
        robot=attach(model("clockwork"))
        pieces=(0..8).mapNotNull { robot.findEntity("Tin$it") }
        Log.i(TAG,"Found parts="+pieces.size)
        pool=attach(model("pool"))
        shadow=attach(model("contact"))
        carriageShadow=attach(model("contact"))
        lamp=attach(model("lamp"))
        forge=attach(model("forge"))
        fountain=attach(model("streamers"))
        train=attach(model("train"))
        val pin=MeshResource.createSphere(.004f)
        val gold=mat(1f,.65f,.17f)
        val pearl=mat(.91f,.94f,1f)
        val mint=mat(.23f,.72f,.87f)
        repeat(64){ dots.add(attach(ModelEntity(pin,if(it%3==0)pearl else gold))) }
        teach.add(attach(model("teachL")))
        teach.add(attach(model("teachR")))
        val champagne=mat(1f,.84f,.51f)
        snowDust=List(26){i ->
            ModelEntity(pin,if(i%3==0)pearl else champagne).also { snow.addChild(it) }
        }
        sledTrail=List(22){i -> attach(ModelEntity(pin,if(i%5==0)champagne else gold)) }
        repeat(2){
            rings.add(attach(model("nimbus")))
            val star=attach(model("star"))
            players.add(Catcher(star,
                List(5){attach(ModelEntity(pin,champagne))},
                List(2){attach(model("lamp"))},
                List(7){attach(ModelEntity(pin,if(it%3==0)champagne else gold))},
                List(4){attach(ModelEntity(pin,gold))}))
        }
        repeat(28) { i ->
            val u=i/28f
            val r=.42f*(1-u)+.05f
            val light=ModelEntity(pin,pearl)
            light.pose(Vector3(r*cos(25*u),.12f+.8f*u,r*sin(25*u)),3.5f)
            tree.addChild(light)
        }
        repeat(175) {
            dust.add(attach(ModelEntity(pin,when(it%5){0->mint;1,2->gold;else->pearl})))
            if(it%20==0)yield()
        }
        best=context.getSharedPreferences("whale",0).getInt("best",0)
        val clips=rig.getAnimationResources()
        Log.i(TAG,"Whale clips="+clips.size)
        clips.firstOrNull()?.let { swimController=rig.playAnimation(it.repeat(9999)) }
        Log.i(TAG,"Ready hand hunt")
    }
    private fun offset(x:Float,y:Float,z:Float,a:Float=yaw)=
        Vector3(x*cos(a)+z*sin(a),y,z*cos(a)-x*sin(a))
    private fun award(g:Catcher,t:Float) {
        if(!g.good) {
            combo=0
            text="脱手了  ·  朝鲸头抛"
        } else {
            combo=if(t-hit<4f) min(5,combo+1) else 1
            val points=100*combo+(if(g.perfect) 150 else 0)+(if(g.dual) 200 else 0)
            score+=points
            feeds++
            if(feeds<=5)unlock[feeds]=t
            burst=target
            text=(if(g.dual)"双星" else if(g.perfect)"神投" else "投喂")+"  ×$combo   +$points"
        }
        hit=t
        Log.i(TAG,"$text feeds=$feeds score=$score")
    }
    private fun play(t:Float) {
        if(begin>=0)return
        begin=t
        ended=false
        feeds=0
        combo=0
        score=0
        lastLap=-1
        hit=-20f
        Log.i(TAG,"Round started")
    }
    private fun input(i:Int,g:Catcher,pinch:HandPinch?,pose:HandPose?,t:Float,elapsed:Float) {
        val side=2*i-1
        val wave=1f+floor(elapsed/15f).coerceIn(0f,2f)
        val phase=t*(1.3f+.45f*wave)+i*2.5f
        val spawn=eye+offset(side*(.089f+.013f*wave*sin(phase)),-.085f+.012f*wave*cos(phase),-.53f+.016f*wave*sin(phase*.72f))
        val valid=pose!=null && pinch!=null && Vector3.distance(pinch.pinchPose.position,eye)<1.35f
        g.lightHand(if(valid && !ended)pose else null,t,yaw*57.29578f)
        g.sparks.forEach { it.hide() }
        if(!valid) {
            if(t-g.lastSeen>.18f) {
                if(g.held) Log.i(TAG,"tracking lost: dropped $i")
                g.held=false
                g.closed=false
            }
        } else if(!ended) {
            g.lastSeen=t
            val p=pinch!!.pinchPose.position
            if(!g.closed && pinch.pinchValue>.68f) {
                g.closed=true
                if(!g.flying && t-g.launch>1f && Vector3.distance(spawn,p)<.132f) {
                    play(t)
                    g.held=true
                    g.grab=p
                    g.dual=false
                    val other=players[1-i]
                    if(other.held){other.dual=true;g.dual=true}
                    Log.i(TAG,"Grab $i $p")
                } else Log.i(TAG,"Miss $i p=$p star=$spawn")
            }
            if(g.closed && pinch.pinchValue<.32f) {
                g.closed=false
                if(g.held) {
                    g.held=false
                    g.from=g.last
                    val delta=g.from-g.grab
                    val along=Vector3.dot(delta,offset(0f,0f,-1f))
                    val lateral=Vector3.dot(delta,offset(1f,0f,0f))
                    val wanted=Vector3.dot(target-eye,offset(1f,0f,0f))
                    g.good=delta.length()>.105f && (delta.y>.069f || along>.085f)
                    val tolerance=if(wave==2f) .69f else .47f
                    if(wave>1f && !orbiting && !g.dual && abs(wanted-lateral*4)>tolerance)g.good=false
                    g.perfect=g.good && abs(wanted-lateral*4)<.32f && delta.length()>.165f
                    g.aim=delta
                    g.launch=t
                    g.flying=true
                    Log.i(TAG,"Throw $i delta=$delta good=${g.good} dual=${g.dual}")
                }
            }
            if(g.held) g.last=p
        }
        val age=t-g.launch
        if(g.flying && age>=.76f) {
            award(g,t)
            g.flying=false
        }
        val u=(age/.76f).coerceIn(0f,1f)
        val pos=when {
            g.held -> g.last
            g.flying && g.good -> Vector3.lerp(g.from,target,u)+(g.aim*.71f+Vector3.UP*.045f)*sin(PI.toFloat()*u)
            g.flying -> g.from+g.aim*u-Vector3.UP*(u*u*.82f)
            else -> spawn
        }
        val scale=when {
            g.held -> .052f
            g.flying -> .052f*(1-u*.7f)
            ended -> .001f
            else -> .047f*ease((age-.76f)/.32f)
        }
        rings[i].pose(pos-offset(0f,0f,-.01f),scale*(1.07f+.085f*sin(t*4)),yaw*57.29578f,side*t*33)
        g.star.pose(pos,scale,yaw*57.29578f+24f*sin(phase),sin(phase)*19f+u*360f)
        if(g.held || g.flying) repeat(4){ j ->
            val a=t*9+j*1.57f
            g.sparks[j].pose(pos+offset(.044f*cos(a),.044f*sin(a),.02f*sin(2*a)),.67f)
        }
    }
    private fun winterLights(t:Float,body:Vector3,angle:Float){
        // The bank slopes down toward the tail. Fade each mote at both ends of its rise.
        snowDust.forEachIndexed { i,mote ->
            val phase=(i*.618034f+t*(.31f+.037f*(i%4)))%1f
            val x=-.34f+.59f*(i+.5f)/snowDust.size+.008f*sin(t*1.5f+i*4f)
            val y=.044f-.285f*x-.115f+.053f*phase+.006f*sin(i*7f)
            mote.pose(Vector3(x,y,.122f+.012f*sin(i*1.7f+t)),.001f+(.72f+.14f*(i%3))*sin(phase*3.14159f))
        }
        // Evaluate the same orbit slightly in the past, in the whale's moving frame.
        fun path(time:Float)=body+offset(.58f*cos(time*2),.46f+.09f*sin(time*3),.33f*sin(time*2),angle)
        sled.pose(path(t),max(.001f,.17f*growth(5,t)),angle*57.29578f+90f-t*114.59f)
        sledTrail.forEachIndexed { i,spark ->
            val u=(i+1f)/sledTrail.size
            val past=t-.05f-.32f*u
            val brightness=growth(5,past)*(1f-.82f*u)*(.92f+.18f*sin(6f*t+i*2.4f))
            if(brightness<=0f)spark.hide()
            else spark.pose(path(past)+Vector3.UP*(.006f*u*sin(i*3.7f+t*3f)-.012f*u*u),1.38f*brightness)
        }
    }
    fun tick() {
        track()
        val t=now
        val h=head.latestData?.hmdPose?:return
        eye=h.position
        val v=h.rotation.rotateVector(Vector3(0f,0f,-1f))
        if(abs(v.z)+abs(v.x)>.12f)yaw=atan2(-v.x,-v.z)
        if(center==null){center=eye;baseYaw=yaw}
        val home=center!!
        val facing=Vector3.dot(v,(home+offset(0f,-.044f,-.88f,baseYaw)-eye).normalize())>.966f
        val data=if(active)hands.latestData else null
        val pinch=listOf(data?.leftPinch,data?.rightPinch)
        if(opened<0f && !ready){
            if(!facing)focus=-1f else if(focus<0f)focus=t
            if(focus>=0f && t-focus>=2.45f)ready=true
        }
        val fill=if(ready)1f else if(focus<0f)0f else ((t-focus)/2.45f).coerceIn(0f,1f)
        var spread=0f
        var caught=0
        if(opened<0f && ready){
            for(i in 0..1){
                val hand=pinch[i]
                val side=2*i-1
                val handle=home+offset(.082f*side,.062f,-.54f,baseYaw)
                if(hand==null || hand.pinchValue<.32f)starts[i]=null
                else if(starts[i]==null && hand.pinchValue>.66f && Vector3.distance(handle,hand.pinchPose.position)<.16f)starts[i]=hand.pinchPose.position
                val origin=starts[i]
                if(origin!=null && hand!=null){
                    caught++
                    spread+=max(0f,side*Vector3.dot(hand.pinchPose.position-origin,offset(1f,0f,0f,baseYaw)))
                }
            }
            if(caught==2 && spread>.119f){
                opened=t
                Log.i(TAG,"Ribbon pulled spread=$spread")
                sound=android.media.MediaPlayer.create(context,com.trae.pico.christmas.R.raw.stardust)
                sound?.apply { isLooping=true;start();Log.i(TAG,"Music Stardust duration=$duration") }
            }
        }
        teach.forEach { it.hide() }
        dots.forEach { it.hide() }
        if(opened<0f){
            val loop=(t-focus-2.45f)%2.5f
            val demo=ease((loop-.6f)/1.05f)*(1-ease((loop-1.95f)/.5f))
            if(!ready){
                dots.forEachIndexed { j,e ->
                    val q=TAU*j/dots.size
                    e.pose(home+offset(.264f*sin(q),.264f*cos(q)-.035f,-.893f,baseYaw),if(j<=fill*dots.size)1.48f else .36f)
                }
            } else for(i in 0..1){
                val side=2*i-1
                val p=home+offset(.082f*side,.062f,-.54f,baseYaw)
                val end=if(starts[i]!=null)pinch[i]!!.pinchPose.position else p+offset(side*.132f*demo,0f,0f,baseYaw)
                teach[i].pose(end,.75f,baseYaw*57.29578f)
                for(j in 0..19){
                    val r=j/19f
                    dots[20*i+j].pose(Vector3.lerp(p,end,r)+Vector3.UP*(.008f*sin(r*3.14f)),if(j==19)1.63f else .62f)
                }
                rings[i].pose(p,.027f,baseYaw*57.29578f,side*t*42)
            }
        }
        if(t-lastCheck>3f && t<130f){
            lastCheck=t
            Log.i(TAG,"Swim time="+swimController?.getTime());sound?.let { Log.i(TAG,"Music playing=${it.isPlaying} at=${it.currentPosition}") }
        }
        val ageBox=if(opened<0f)-1f else t-opened
        toys(t,home,ageBox)
        val emerge=ease((ageBox-.63f)/2.58f)
        keyLight.pose(home)
        keyLight.components[TransformComponent::class.java]?.setEulerAngles(
            EulerAngles(-47f,baseYaw*57.29578f-32f,0f))
        if(ageBox<3.21f){
            val leap=sin(emerge*3.14159f)
            val location=home+offset(.235f*sin(t*1.25f)*emerge,-.22f+.267f*emerge+.22f*leap+.078f*sin(t*1.76f)*emerge,-.84f-(1.1f+.27f*cos(t*1.3f))*emerge+.23f*leap,baseYaw)
            val degree=baseYaw*57.29578f
            island.pose(location,max(.001f,(1.26f+.142f*sin(t*1.3f))*emerge+.29f*leap),degree+18f*sin(t*.9f)*emerge,15f*leap+6f*cos(t*1.76f)*emerge)
            snow.hide()
            sledTrail.forEach { it.hide() }
            cabinShadow.hide()
            pineShadow.hide()
            house.hide()
            deer.hide()
            tree.hide()
            sled.hide()
            plume.hide()
            players.forEachIndexed { i,g ->
                g.star.hide()
                if(!ready || opened>=0f)rings[i].hide()
                g.clearHand()
                g.sparks.forEach { it.hide() }
            }
            dial.pose(home+offset(0f,.115f,-2.86f,baseYaw),.97f,degree,5f*sin(.6f*t))
            val pulse=ease((ageBox-.16f)/1.85f)
            nova.pose(home+offset(0f,0f,-.94f,baseYaw),.001f+1.04f*sin(3.14159f*pulse),degree,90f*pulse)
            dust.forEachIndexed { i,e ->
                val q=i*2.39996f+t*.6f
                val r=.24f+.013f*(i%17)+pulse*.64f
                e.pose(home+offset(r*cos(q),r*sin(q)-.3f*pulse,.16f*sin(q*3f)-1.11f,baseYaw),.24f+.55f*abs(sin(t*2+i))+1.9f*sin(pulse*3.14159f))
            }
            if(ageBox<0f){
                label(when{
                    !active->"请允许手部追踪"
                    !ready->"①    面向礼盒，等光环亮满"
                    caught==2->"向两边拉开    ←      →"
                    caught==1->"另一只手也捏住金环"
                    else->"②    双手捏住金环，向外拉"
                })
                board.pose(eye+offset(0f,.74f,-1.47f),.86f,yaw*57.29578f)
            }else board.hide()
            return
        }
        val elapsed=if(begin<0)0f else t-begin
        if(elapsed>=ROUND && !ended) {
            ended=true
            players.forEach { it.held=false;it.closed=false }
        }
        val swim=if(begin<0)t else elapsed
        val lap=floor(swim/15f).toInt()
        val part=swim%15f
        val orbit=if(begin<0||ended)0f else ease((part-9.4f)/5.55f)
        if(begin>=0 && !ended && lap!=lastLap && lastLap!=lap+10) {
            lastLap=lap
            Log.i(TAG,"Lap $lap")
        }
        orbiting=orbit in .08f.. .92f
        swimController?.setSpeed(if(orbiting)1.32f else .98f)
        val angle=baseYaw+orbit*TAU
        val radius=1.94f+.27f*cos(swim*1.3f)+.16f*sin(orbit*TAU)
        val finish=ease((elapsed-ROUND)/1.8f)
        val x=.235f*sin(swim*1.25f)*(1-finish)
        val y=.047f+.078f*sin(swim*1.76f)+.43f*sin(orbit*3.14159f)-.22f*finish
        val body=center!!+offset(x,y,-radius,angle)
        if(orbit>.47f && orbit<.53f && lastLap==lap) {
            Log.i(TAG,"Behind lap=$lap offset=${body-center!!}")
            lastLap=lap+10
        }
        target=body+offset(-.30f,-.085f,.09f,angle)
        val scale=1.26f+.142f*sin(swim*1.3f)+.14f*finish
        island.pose(body,scale,angle*57.29578f+18f*sin(swim*.9f),6f*cos(swim*1.76f))
        snow.pose(Vector3.ZERO,max(.001f,growth(1,t)))
        // Follow the snow bank slope y = .044 - .285*x, just above its crest.
        pineShadow.pose(Vector3(-.055f,.067f,0f),max(.001f,.085f*growth(1,t)),0f,-15.9f)
        cabinShadow.pose(Vector3(-.214f,.112f,.01f),max(.001f,.095f*growth(2,t)),0f,-15.9f)
        tree.pose(Vector3(-.055f,.058f,0f),max(.001f,.372f*growth(1,t)))
        house.pose(Vector3(-.214f,.097f,.015f),max(.001f,.21f*growth(2,t)),20f)
        deer.pose(Vector3(.125f,.007f+.008f*abs(sin(4*t)),0f),max(.001f,.19f*growth(1,t)),12f)
        winterLights(t,body,angle)

        input(0,players[0],data?.leftPinch,data?.left,t,elapsed)
        input(1,players[1],data?.rightPinch,data?.right,t,elapsed)
        val holder=players.firstOrNull{it.held}
        if(holder!=null && !orbiting){
            for(i in 1..22){
                val u=i/23f
                dots[i].pose(Vector3.lerp(holder.last,target,u)+Vector3.UP*(.21f*sin(3.14159f*u)),(.47f+.28f*u)*(1+.33f*sin(24*u-t*9)))
            }
        } else if(!ended && feeds==0 && !players.any{it.flying}){
            val u=(ageBox-3.21f)%3.05f
            val lift=ease((u-1.1f)/1.04f)
            val approach=1-ease(u/.85f)+ease((u-2.52f)/.51f)
            val s=eye+offset(.089f,-.085f,-.53f)
            val dest=s+offset(.071f*approach-.046f*lift,.147f*lift-.05f*approach,.023f)
            teach[1].pose(dest,.8f*(1-ease((u-2.3f)/.66f))+.001f,yaw*57.29578f)
            for(i in 0..13)dots[i].pose(s+offset(-.046f*i/13,.147f*i/13,.015f),.35f+.28f*sin(i*.45f-5*t))
        } else if(orbiting){
            val side=if(Vector3.dot(target-eye,offset(1f,0f,0f))>0)1 else -1
            for(i in 0..21)dots[i].pose(eye+offset(side*(.51f-.009f*i+.024f*sin(t*6)),.035f+.02f*sin(i*.17f),-.89f),1.4f-i*.057f)
        }
        val hint=when {
            !active -> "请在应用权限中允许手部追踪"
            holder!=null && feeds==0 -> "④    沿光点抬手，再松开"
            feeds==0 && !ended && !players.any{it.flying} -> "③    拇指和食指捏住金星"
            ended -> "本局 $score    最佳 ${max(best,score)}    投喂 $feeds"
            t-hit<1.15f && combo>0 && feeds in 1..5 -> listOf("","松林与驯鹿","雪屋亮灯","午夜列车","发条伙伴","飞天雪橇")[feeds]+"    ✦    $score 分"
            t-hit<1.15f -> "$text    $score 分"
            players.all{it.held} -> "双星合击    ↑    同时松手"
            orbiting -> "星鲸正在绕场   ·   继续投喂"
            lap>=1 && part<2.5f -> "第 ${lap+1} 波  ·  瞄准鲸头或用双星"
            else -> "第 ${1+lap} 波     ${ceil(ROUND-elapsed).toInt()} 秒      $score 分"
        }
        label(hint)
        board.pose(eye+offset(0f,.825f,-1.47f),.9f,yaw*57.29578f)
        dial.pose(center!!+offset(0f,.115f,-2.86f,baseYaw),.97f+.028f*sin(t*2),baseYaw*57.29578f,5f*sin(.6f*t))
        val bank=6f*cos(swim*1.76f)
        val heading=angle+.314f*sin(swim*.9f)
        plume.pose(body+offset(.478f*scale,(.033f+.0084f*bank)*scale,-.218f*scale,heading),.91f,heading*57.29578f+9f*sin(t),bank+6f*sin(t*2))
        val age=t-hit
        if(combo>0 && age in 0f..1.18f){
            val r=age/1.18f
            nova.pose(burst+offset(0f,0f,.13f,angle),.01f+.88f*sin(PI.toFloat()*sqrt(r)),angle*57.29578f,24*r)
        } else nova.hide()
        dust.forEachIndexed { i,e ->
            if(i>=110){
                val p=i*2.4f
                val distance=1.3f+(i%16)*.14f
                val drift=.055f*sin(t*1.2f+p)
                e.pose(center!!+Vector3(sin(p)*distance+drift,1.35f-2.7f*((t*.097f+i*.618f)%1f),cos(p)*distance),1.1f+.22f*(i%4))
            } else {
                val q=i/110f*TAU
                val a=q+t*2.1f
                val trail=body+offset(.69f*cos(q),.12f*sin(a*2)-.12f,.44f*sin(q),angle)
                if(i<24 && finish==0f && players.any{it.held}) {
                    val r=.123f+.013f*sin(t*7)
                    e.pose(target+offset(r*cos(q*110/24),r*sin(q*110/24),.21f,angle),1.78f)
                    return@forEachIndexed
                }
                val heart=center!!+offset(.52f*sin(q)*sin(q)*sin(q),.41f+.031f*(13*cos(q)-5*cos(2*q)-2*cos(3*q)-cos(4*q)),-1.8f,baseYaw)
                val flash=if(t-hit<1.15f && combo>0)sin(PI.toFloat()*(t-hit)/1.15f) else 0f
                val spark=burst+offset(cos(q)*.65f,sin(q)*.65f,.4f*sin(5*q),angle)
                val point=if(i%3!=0 && flash>0) Vector3.lerp(trail,spark,flash) else trail
                e.pose(Vector3.lerp(point,heart,finish),.82f+.46f*sin(i*37f+4*t)+flash*1.05f+1.25f*finish)
            }
        }
        if(elapsed>ROUND+5f) {
            best=max(best,score)
            context.getSharedPreferences("whale",0).edit().putInt("best",best).apply()
            Log.i(TAG,"Round over feeds=$feeds score=$score")
            sound?.release()
            sound=null
            ready=false
            starts.fill(null)
            focus=-1f
            opened=-1f
            unlock.fill(-1f)
            feeds=0
            begin=-1f
            ended=false
            center=eye
            baseYaw=yaw
        }
    }
    fun dispose() {
        sound?.release()
        if(active) hands.stop()
        head.stop()
        roots.forEach { runCatching { it.destroy(true) } }
        roots.clear()
    }
}
