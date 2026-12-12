package com.nika.monika.survival

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*
import kotlin.random.Random

class GameView(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rng = Random(18)
    private data class Thing(var x: Float, var y: Float, var kind: Int, var taken: Boolean = false)
    private data class Zombie(var x: Float, var y: Float, var hp: Int = 3)
    private val trees = mutableListOf<Thing>()
    private val loot = mutableListOf<Thing>()
    private val zombies = mutableListOf<Zombie>()
    private var px = 0f; private var py = 0f
    private var hp = 100f; private var stamina = 100f
    private var wood = 0; private var stone = 0; private var berries = 0
    private var day = 1; private var message = "Найди ресурсы. Не подпускай заражённых."
    private var messageUntil = 0L
    private var last = System.currentTimeMillis()
    private var moveX = 0f; private var moveY = 0f
    private var joystickPointer = -1
    private var attackPressed = false
    private var collectPressed = false
    private var hitCooldown = 0f
    private var worldW = 1800f; private var worldH = 1200f
    private var camX = 0f; private var camY = 0f
    private val joystick = RectF()
    private val attackBtn = RectF()
    private val collectBtn = RectF()
    private val mapBtn = RectF()
    private var showBag = false

    init {
        repeat(42) { trees.add(Thing(rng.nextFloat()*worldW, rng.nextFloat()*worldH, 0)) }
        repeat(28) { loot.add(Thing(rng.nextFloat()*worldW, rng.nextFloat()*worldH, if(it%3==0) 1 else 2)) }
        repeat(7) { zombies.add(Zombie(250+rng.nextFloat()*1300, 180+rng.nextFloat()*850)) }
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w=width.toFloat(); val h=height.toFloat()
        if(px==0f){px=worldW/2;py=worldH/2}
        val dt=((System.currentTimeMillis()-last).coerceAtMost(50))/1000f; last=System.currentTimeMillis()
        update(dt)
        camX=(px-w/2).coerceIn(0f,(worldW-w).coerceAtLeast(0f))
        camY=(py-h/2).coerceIn(0f,(worldH-h).coerceAtLeast(0f))
        c.save(); c.translate(-camX,-camY)
        drawGround(c)
        trees.filter{!it.taken}.forEach{drawTree(c,it.x,it.y)}
        loot.filter{!it.taken}.forEach{drawLoot(c,it)}
        zombies.forEach{drawZombie(c,it)}
        drawPlayer(c,px,py)
        c.restore()
        drawHud(c,w,h)
        postInvalidateOnAnimation()
    }

    private fun update(dt: Float) {
        if(hp<=0) { message="Ты потеряла сознание. Нажми «Снова», чтобы продолжить."; return }
        val speed=if(stamina>5) 205f else 115f
        val nx=(moveX*speed*dt); val ny=(moveY*speed*dt)
        if(abs(nx)+abs(ny)>0.1f){px=(px+nx).coerceIn(30f,worldW-30);py=(py+ny).coerceIn(30f,worldH-30);stamina=(stamina-5*dt).coerceAtLeast(0f)}
        else stamina=(stamina+7*dt).coerceAtMost(100f)
        hitCooldown=(hitCooldown-dt).coerceAtLeast(0f)
        zombies.forEach { z ->
            val dx=px-z.x; val dy=py-z.y; val d=hypot(dx,dy)
            if(d<330 && d>5){z.x+=dx/d*68f*dt;z.y+=dy/d*68f*dt}
            if(d<37){hp=(hp-10*dt).coerceAtLeast(0f)}
        }
        if(attackPressed && hitCooldown==0f){attack();hitCooldown=.48f}
        if(collectPressed){collect();collectPressed=false}
    }

    private fun drawGround(c:Canvas){
        c.drawColor(Color.rgb(57,69,53))
        p.color=Color.rgb(67,78,58);p.style=Paint.Style.FILL
        for(x in 0..18) for(y in 0..12){
            val xx=x*100f;val yy=y*100f
            p.color=if((x+y)%2==0)Color.rgb(63,75,55) else Color.rgb(59,71,52)
            c.drawRect(xx,yy,xx+100,yy+100,p)
            p.color=Color.argb(35,20,25,18)
            repeat(5){i->c.drawCircle(xx+rngOffset(x,y,i),yy+rngOffset(y,x,i),2.5f,p)}
        }
        // Worn dirt track
        p.color=Color.rgb(91,83,66);p.strokeWidth=95f;p.style=Paint.Style.STROKE
        val path=Path().apply{moveTo(0f,850f);cubicTo(450f,730f,900f,930f,1800f,690f)}
        c.drawPath(path,p);p.style=Paint.Style.FILL
    }
    private fun rngOffset(a:Int,b:Int,i:Int)=((a*31+b*17+i*13)%91).toFloat()+4
    private fun drawTree(c:Canvas,x:Float,y:Float){
        p.color=Color.argb(55,0,0,0);c.drawOval(x-31,y+10,x+35,y+31,p)
        p.color=Color.rgb(79,57,39);c.drawRoundRect(x-8,y-4,x+9,y+35,5f,5f,p)
        p.color=Color.rgb(31,54,37);c.drawCircle(x,y-13, thirty(35),p)
        p.color=Color.rgb(43,70,44);c.drawCircle(x-15,y-23,22f,p)
        p.color=Color.rgb(54,82,49);c.drawCircle(x+15,y-22,19f,p)
    }
    private fun thirty(v:Int)=v.toFloat()
    private fun drawLoot(c:Canvas,t:Thing){
        p.color=if(t.kind==1)Color.rgb(169,133,75) else Color.rgb(126,133,127)
        c.drawRoundRect(t.x-10,t.y-8,t.x+10,t.y+8,4f,4f,p)
        p.color=Color.argb(120,255,255,220);c.drawCircle(t.x-3,t.y-3,3f,p)
    }
    private fun drawZombie(c:Canvas,z:Zombie){
        p.color=Color.argb(65,0,0,0);c.drawOval(z.x-17,z.y+12,z.x+19,z.y+22,p)
        p.color=Color.rgb(105,117,91);c.drawRoundRect(z.x-13,z.y-18,z.x+13,z.y+19,8f,8f,p)
        p.color=Color.rgb(74,89,67);c.drawCircle(z.x,z.y-17,12f,p)
        p.color=Color.rgb(180,62,49);c.drawCircle(z.x-4,z.y-19,2.2f,p);c.drawCircle(z.x+4,z.y-19,2.2f,p)
    }
    private fun drawPlayer(c:Canvas,x:Float,y:Float){
        p.color=Color.argb(75,0,0,0);c.drawOval(x-19,y+15,x+20,y+26,p)
        p.color=Color.rgb(40,55,62);c.drawRoundRect(x-13,y-11,x+13,y+20,7f,7f,p)
        p.color=Color.rgb(196,164,132);c.drawCircle(x,y-18,10f,p)
        p.color=Color.rgb(48,38,35);c.drawArc(x-10,y-28,x+10,y-9,180f,180f,true,p)
        p.color=Color.rgb(188,203,193);c.drawCircle(x+5,y-20,2f,p)
    }
    private fun drawHud(c:Canvas,w:Float,h:Float){
        p.color=Color.argb(205,15,21,23);c.drawRoundRect(15f,14f,255f,96f,14f,14f,p)
        text(c,"ПОСЛЕ СИГНАЛА",29f,39f,17f,Color.WHITE,true)
        text(c,"ДЕНЬ $day   •   УБЕЖИЩЕ: 0%",29f,63f,11f,Color.LTGRAY)
        bar(c,29f,76f,210f,7f,hp/100f,Color.rgb(187,76,64))
        p.color=Color.argb(205,15,21,23);c.drawRoundRect(w-190,14f,w-15,96f,14f,14f,p)
        text(c,"🎒 РЕСУРСЫ",w-175,39f,14f,Color.WHITE,true)
        text(c,"Дерево $wood   Камень $stone",w-175,62f,11f,Color.LTGRAY)
        text(c,"Ягоды $berries",w-175,80f,11f,Color.rgb(164,211,155))
        joystick.set(24f,h-172f,180f,h-16f);attackBtn.set(w-146f,h-104f,w-24f,h-16f);collectBtn.set(w-280f,h-87f,w-158f,h-16f);mapBtn.set(w-120f,110f,w-20f,160f)
        p.color=Color.argb(90,220,235,225);c.drawCircle(joystick.centerX(),joystick.centerY(),69f,p)
        p.color=Color.argb(180,60,83,76);c.drawCircle(joystick.centerX()+moveX*28,joystick.centerY()+moveY*28,27f,p)
        button(c,attackBtn,"УДАР",Color.rgb(133,55,48));button(c,collectBtn,"СБОР",Color.rgb(73,105,75))
        button(c,mapBtn,"КАРТА",Color.rgb(60,77,78))
        if(System.currentTimeMillis()<messageUntil || message.isNotEmpty()){
            p.color=Color.argb(205,15,21,23);c.drawRoundRect(w*.25f,h-70,w*.75f,h-28,10f,10f,p)
            text(c,message,w*.27f,h-43,12f,Color.WHITE)
        }
        if(showBag){
            p.color=Color.argb(235,12,17,20);c.drawRoundRect(w*.27f,h*.2f,w*.73f,h*.8f,18f,18f,p)
            text(c,"РЮКЗАК",w*.31f,h*.31f,22f,Color.WHITE,true)
            text(c,"Дерево: $wood",w*.31f,h*.42f,16f,Color.LTGRAY)
            text(c,"Камень: $stone",w*.31f,h*.50f,16f,Color.LTGRAY)
            text(c,"Ягоды: $berries",w*.31f,h*.58f,16f,Color.LTGRAY)
            text(c,"Касание по окну — закрыть",w*.31f,h*.69f,12f,Color.LTGRAY)
        }
    }
    private fun button(c:Canvas,r:RectF,label:String,color:Int){p.color=Color.argb(220,15,20,22);c.drawRoundRect(r,24f,24f,p);p.color=color;c.drawRoundRect(r.left+3,r.top+3,r.right-3,r.bottom-3,21f,21f,p);text(c,label,r.centerX()-25,r.centerY()+5,15f,Color.WHITE,true)}
    private fun bar(c:Canvas,x:Float,y:Float,w:Float,h:Float,f:Float,color:Int){p.color=Color.DKGRAY;c.drawRoundRect(x,y,x+w,y+h,4f,4f,p);p.color=color;c.drawRoundRect(x,y,x+w*f,y+h,4f,4f,p)}
    private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,bold:Boolean=false){p.color=color;p.textSize=size;p.typeface=if(bold)Typeface.create("sans-serif",Typeface.BOLD) else Typeface.create("sans-serif",Typeface.NORMAL);p.style=Paint.Style.FILL;c.drawText(s,x,y,p)}
    private fun nearest():Thing?=(trees+loot).filter{!it.taken&&hypot(it.x-px,it.y-py)<78}.minByOrNull{hypot(it.x-px,it.y-py)}
    private fun collect(){
        val t=nearest()
        if(t==null){message="Рядом ничего нет";messageUntil=System.currentTimeMillis()+1800;return}
        t.taken=true
        when(t.kind){0->{wood+=2;message="Собрано: древесина +2"};1->{berries+=2;message="Собрано: ягоды +2"};else->{stone+=2;message="Собрано: камень +2"}}
        messageUntil=System.currentTimeMillis()+2200
    }
    private fun attack(){
        val z=zombies.minByOrNull{hypot(it.x-px,it.y-py)}
        if(z!=null&&hypot(z.x-px,z.y-py)<85){z.hp--;if(z.hp<=0){zombies.remove(z);message="Заражённый повержен"}else message="Попадание!"}
        else message="Слишком далеко для удара"
        messageUntil=System.currentTimeMillis()+1400
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val x=e.x;val y=e.y;val h=height.toFloat();val w=width.toFloat()
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(showBag){showBag=false;return true}
                when{
                    x>w-120&&y in 105f..165f->{showBag=true}
                    x>attackBtn.left&&y>h-120->{attackPressed=true}
                    x>collectBtn.left&&x<attackBtn.left&&y>h-120->{collectPressed=true}
                    x<205f&&y>h-190->{joystickPointer=e.getPointerId(e.actionIndex);updateStick(x,y)}
                }
            }
            MotionEvent.ACTION_MOVE->{if(joystickPointer!=-1){val i=e.findPointerIndex(joystickPointer);if(i>=0)updateStick(e.getX(i),e.getY(i))}}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP,MotionEvent.ACTION_CANCEL->{
                if(e.getPointerId(e.actionIndex)==joystickPointer){joystickPointer=-1;moveX=0f;moveY=0f}
                attackPressed=false
            }
        }
        return true
    }
    private fun updateStick(x:Float,y:Float){val cx=109f;val cy=height-94f;val dx=x-cx;val dy=y-cy;val d=hypot(dx,dy).coerceAtLeast(1f);val m=(d/55f).coerceAtMost(1f);moveX=dx/d*m;moveY=dy/d*m}
}
