import { Fragment } from 'react'
import { adminApi } from '../api'
import { useLiveData } from '../hooks'
import type { Activity } from '../types'
import { PageTitle } from '../components/PageTitle'

const dayLabel = (timestamp: number) => new Date(timestamp).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })

export default function JournalPage() {
  const [activities] = useLiveData<Activity[]>(adminApi.getActivities, [])
  return <><PageTitle eyebrow="TRAÇABILITÉ" title="Journal d’activité" description="Historique horodaté des commandes administrateur, des signalements et des sessions." /><section className="panel journal-panel">{activities.length === 0 && <div className="journal-date">Aucune activité enregistrée pour le moment.</div>}{activities.map((activity, index) => {
    // Un intertitre est inséré à chaque changement de jour.
    const newDay = index === 0 || dayLabel(activities[index - 1].timestamp) !== dayLabel(activity.timestamp)
    return <Fragment key={`${activity.timestamp}-${index}`}>{newDay && <div className="journal-date" style={index > 0 ? { paddingTop: 15 } : undefined}>{dayLabel(activity.timestamp)}</div>}<div className="journal-item"><span className={`activity-dot ${activity.tone}`} /><time>{activity.time}</time><div><b>{activity.title}</b><p>{activity.detail}</p></div><span className="journal-admin">{activity.admin ?? 'Automatique'}</span></div></Fragment>
  })}</section></>
}
