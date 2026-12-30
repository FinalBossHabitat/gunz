package kr.gunz;

import java.util.*;

/** Short, bounded routes around cover. Never load chunks from the search. */
final class BotRoute {
    record Cell(int x,int y,int z) {
        int distance(Cell other) {
            return Math.abs(x-other.x)+Math.abs(z-other.z)+Math.abs(y-other.y);
        }
    }
    interface Floor { boolean open(int x,int y,int z); }
    private record Node(Cell at,Node parent,int cost,int estimate) {}
    private static final int[][] DIR={{1,0},{-1,0},{0,1},{0,-1}};
    private static final int[] HEIGHTS={0,1,-1,-2};
    static Deque<Cell> find(Cell start,Cell goal,Floor floor) {
        var queue=new PriorityQueue<Node>(Comparator.comparingInt(Node::estimate));
        var seen=new HashSet<Cell>();
        Node best=new Node(start,null,0,start.distance(goal));
        queue.add(best);
        while (!queue.isEmpty() && seen.size()<512) {
            Node current=queue.remove();
            Cell at=current.at;
            if (!seen.add(at)) continue;
            if (at.distance(goal)<best.at.distance(goal)) best=current;
            if (at.equals(goal)) break;
            for (int[] d:DIR) {
                for (int dy:HEIGHTS) {
                    Cell next=new Cell(at.x+d[0],at.y+dy,at.z+d[1]);
                    if (seen.contains(next)) break;
                    if (!floor.open(next.x,next.y,next.z)) continue;
                    int cost=current.cost+1+Math.abs(dy);
                    queue.add(new Node(next,current,cost,cost+2*next.distance(goal)));
                    break;
                }
            }
        }
        Deque<Cell> route=new ArrayDeque<>();
        for (;best.parent!=null;best=best.parent) route.addFirst(best.at);
        return route;
    }
}
